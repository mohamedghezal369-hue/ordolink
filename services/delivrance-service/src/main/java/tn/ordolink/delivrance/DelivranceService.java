package tn.ordolink.delivrance;

import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DelivranceService {
    private static final Logger log = LoggerFactory.getLogger(DelivranceService.class);
    private final DelivranceRepository deliveries;
    private final RemoteClients clients;
    private final AssuranceClient assurance;
    private final RabbitTemplate rabbit;
    private final String failAt;
    private final Retry ordonnanceRetry = Retry.of("ordonnance-delivery", RetryConfig.custom()
            .maxAttempts(3).waitDuration(Duration.ofMillis(250)).retryExceptions(RuntimeException.class).build());

    public DelivranceService(DelivranceRepository deliveries, RemoteClients clients, AssuranceClient assurance,
                             RabbitTemplate rabbit, @Value("${ordolink.saga.fail-at:}") String failAt) {
        this.deliveries = deliveries; this.clients = clients; this.assurance = assurance; this.rabbit = rabbit;
        this.failAt = failAt == null ? "" : failAt.trim().toUpperCase();
    }

    public Delivrance deliver(UUID ordonnanceId, String pharmacieId) {
        var previous = deliveries.findByOrdonnanceId(ordonnanceId);
        if (previous.isPresent()) return previous.get();
        RemoteClients.OrdonnanceData ordonnance = clients.ordonnance(ordonnanceId);
        if (ordonnance == null) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "ordonnance-service returned an empty response");
        if (!"ACTIVE".equals(ordonnance.statut())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Ordonnance must be ACTIVE");
        if (ordonnance.dateExpiration().isBefore(LocalDate.now())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Ordonnance is expired");

        Delivrance delivery;
        try {
            delivery = deliveries.save(new Delivrance(ordonnanceId, pharmacieId));
        } catch (DataIntegrityViolationException ex) {
            return deliveries.findByOrdonnanceId(ordonnanceId).orElseThrow(() -> ex);
        }
        List<UUID> reserved = new ArrayList<>();
        Set<UUID> confirmed = new HashSet<>();
        String remboursementId = null;
        try {
            failIf("STOCK");
            BigDecimal total = BigDecimal.ZERO;
            for (RemoteClients.LigneData line : ordonnance.lignes()) {
                RemoteClients.MedicamentData medication = clients.medicament(line.medicamentId());
                if (medication == null || medication.prix() == null) throw new IllegalStateException("No price for medicament " + line.medicamentId());
                total = total.add(medication.prix().multiply(BigDecimal.valueOf(line.quantite())));
                RemoteClients.ReservationData reservation = clients.reserve(pharmacieId, line.medicamentId(), line.quantite());
                if (reservation == null) throw new IllegalStateException("Empty reservation response");
                reserved.add(reservation.id());
            }
            delivery.setMontantTotal(total.setScale(2, RoundingMode.HALF_UP));
            reserved.forEach(delivery::addReservation);

            failIf("ASSURANCE");
            RemoteClients.PatientData patient = clients.patient(ordonnance.patientId());
            if (patient == null || patient.numeroAssure() == null || patient.numeroAssure().isBlank()) throw new IllegalStateException("Patient has no assurance number");
            AssuranceClient.Coverage coverage = assurance.verify(patient.numeroAssure(), ordonnanceId);
            if (!coverage.covered()) throw new AssuranceClient.OrdonnanceNonCouverteException("Insurance coverage is inactive");
            AssuranceClient.Refund refund = assurance.calculate(patient.numeroAssure(), ordonnanceId, delivery.getMontantTotal());
            remboursementId = refund.id();
            delivery.setRefund(refund.id(), refund.amount());

            failIf("CONFIRM");
            for (UUID reservationId : reserved) {
                clients.confirm(reservationId);
                confirmed.add(reservationId);
            }

            try {
                Supplier<RemoteClients.OrdonnanceData> deliverCall = () -> {
                    failIf("ORDONNANCE");
                    return clients.deliver(ordonnanceId);
                };
                ordonnanceRetry.executeSupplier(deliverCall);
            } catch (RuntimeException ex) {
                compensate(delivery, reserved, confirmed, remboursementId, ex);
                delivery.setStatut(Delivrance.Statut.A_TRAITER_MANUELLEMENT);
                delivery.setMotifEchec("ordonnance-service failed after 3 attempts: " + safeMessage(ex));
                deliveries.save(delivery);
                log.warn("DELIVRANCE A_TRAITER_MANUELLEMENT: deliveryId={} ordonnanceId={} after three ordonnance-service attempts; stock and reimbursement compensation attempted", delivery.getId(), ordonnanceId, ex);
                return delivery;
            }

            delivery.setStatut(Delivrance.Statut.CONFIRMEE);
            deliveries.save(delivery);
            try {
                rabbit.convertAndSend("ordolink.events", "delivrance.confirmee",
                        new DelivranceConfirmee(delivery.getId(), ordonnanceId, ordonnance.patientId(), delivery.getMontantTotal(), delivery.getMontantRembourse()));
            } catch (RuntimeException ex) {
                log.error("Delivery {} confirmed but event publication failed", delivery.getId(), ex);
            }
            return delivery;
        } catch (RuntimeException ex) {
            compensate(delivery, reserved, confirmed, remboursementId, ex);
            delivery.setStatut(Delivrance.Statut.ANNULEE);
            delivery.setMotifEchec(safeMessage(ex));
            return deliveries.save(delivery);
        }
    }

    public Delivrance get(UUID id) { return deliveries.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Delivrance not found")); }
    public Delivrance getByOrdonnance(UUID ordonnanceId) { return deliveries.findByOrdonnanceId(ordonnanceId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No delivrance found for this ordonnance")); }
    public List<Delivrance> byPatient(UUID patientId) {
        List<Delivrance> result = new ArrayList<>();
        for (Delivrance delivery : deliveries.findAll()) {
            RemoteClients.OrdonnanceData ordonnance = clients.ordonnance(delivery.getOrdonnanceId());
            if (ordonnance != null && patientId.equals(ordonnance.patientId())) result.add(delivery);
        }
        return result;
    }
    public RemoteClients.OrdonnanceData ordonnance(UUID id) { return clients.ordonnance(id); }

    private void compensate(Delivrance delivery, List<UUID> reserved, Set<UUID> confirmed, String refundId, RuntimeException cause) {
        if (refundId != null) {
            try { assurance.cancel(refundId); }
            catch (RuntimeException compensationError) { log.error("Could not cancel reimbursement {} for delivery {}", refundId, delivery.getId(), compensationError); }
        }
        for (UUID id : reserved) {
            try {
                if (confirmed.contains(id)) clients.compensateConfirmed(id);
                else clients.release(id);
            } catch (RuntimeException compensationError) {
                if (!confirmed.contains(id)) {
                    try { clients.compensateConfirmed(id); }
                    catch (RuntimeException secondError) { compensationError.addSuppressed(secondError); }
                }
                log.error("Could not compensate stock reservation {} for delivery {} after {}", id, delivery.getId(), safeMessage(cause), compensationError);
            }
        }
    }
    private void failIf(String step) { if (step.equals(failAt)) throw new IllegalStateException("Forced demo failure at " + step); }
    private static String safeMessage(Throwable ex) { return ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage(); }

    public record DelivranceConfirmee(UUID delivranceId, UUID ordonnanceId, UUID patientId, BigDecimal montantTotal, BigDecimal montantRembourse) {}
}
