package tn.ordolink.delivrance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyInt;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.dao.DataIntegrityViolationException;

class DelivranceServiceTest {
    private static final UUID ORDONNANCE_ID = UUID.randomUUID();
    private static final UUID PATIENT_ID = UUID.randomUUID();
    private static final UUID MEDICAMENT_ID = UUID.randomUUID();
    private static final UUID RESERVATION_ID = UUID.randomUUID();

    @Test void nominalDeliveryConfirmsStockAndPublishesEvent() {
        Fixture f = new Fixture("");
        Delivrance result = f.service.deliver(ORDONNANCE_ID, "PHARMACIE-1");
        assertEquals(Delivrance.Statut.CONFIRMEE, result.getStatut());
        assertEquals(new BigDecimal("10.00"), result.getMontantTotal());
        assertEquals(new BigDecimal("7.00"), result.getMontantRembourse());
        verify(f.clients).confirm(RESERVATION_ID);
        verify(f.clients, never()).release(RESERVATION_ID);
        verify(f.rabbit).convertAndSend("ordolink.events", "delivrance.confirmee",
                new DelivranceService.DelivranceConfirmee(result.getId(), ORDONNANCE_ID, PATIENT_ID, new BigDecimal("10.00"), new BigDecimal("7.00")));
    }

    @Test void stockFailureCancelsWithoutCreatingReservations() {
        Fixture f = new Fixture("STOCK");
        Delivrance result = f.service.deliver(ORDONNANCE_ID, "PHARMACIE-1");
        assertEquals(Delivrance.Statut.ANNULEE, result.getStatut());
        verify(f.clients, never()).reserve(anyString(), any(), anyInt());
    }

    @Test void assuranceFailureReleasesReservations() {
        Fixture f = new Fixture("ASSURANCE");
        Delivrance result = f.service.deliver(ORDONNANCE_ID, "PHARMACIE-1");
        assertEquals(Delivrance.Statut.ANNULEE, result.getStatut());
        verify(f.clients).release(RESERVATION_ID);
        verify(f.assurance, never()).cancel(anyString());
    }

    @Test void confirmFailureCancelsRefundAndReleasesReservations() {
        Fixture f = new Fixture("CONFIRM");
        Delivrance result = f.service.deliver(ORDONNANCE_ID, "PHARMACIE-1");
        assertEquals(Delivrance.Statut.ANNULEE, result.getStatut());
        verify(f.assurance).cancel("REF-1");
        verify(f.clients).release(RESERVATION_ID);
    }

    @Test void ordonnanceFailureRetriesAndCompensatesBeforeManualHandling() {
        Fixture f = new Fixture("ORDONNANCE");
        Delivrance result = f.service.deliver(ORDONNANCE_ID, "PHARMACIE-1");
        assertEquals(Delivrance.Statut.A_TRAITER_MANUELLEMENT, result.getStatut());
        assertNotNull(result.getMotifEchec());
        verify(f.assurance).cancel("REF-1");
        verify(f.clients).compensateConfirmed(RESERVATION_ID);
    }

    @Test void concurrentDuplicateReturnsExistingDeliveryWithoutStartingSaga() {
        Fixture f = new Fixture("");
        Delivrance existing = new Delivrance(ORDONNANCE_ID, "PHARMACIE-1");
        when(f.repository.findByOrdonnanceId(ORDONNANCE_ID)).thenReturn(Optional.empty(), Optional.of(existing));
        when(f.repository.save(any(Delivrance.class))).thenThrow(new DataIntegrityViolationException("duplicate ordonnanceId"));

        Delivrance result = f.service.deliver(ORDONNANCE_ID, "PHARMACIE-1");

        assertSame(existing, result);
        verify(f.clients, never()).reserve(anyString(), any(), anyInt());
        verify(f.assurance, never()).verify(anyString(), any());
    }

    private static final class Fixture {
        final DelivranceRepository repository = mock(DelivranceRepository.class);
        final RemoteClients clients = mock(RemoteClients.class);
        final AssuranceClient assurance = mock(AssuranceClient.class);
        final RabbitTemplate rabbit = mock(RabbitTemplate.class);
        final DelivranceService service;
        Fixture(String failAt) {
            when(repository.findByOrdonnanceId(ORDONNANCE_ID)).thenReturn(Optional.empty());
            when(repository.save(any(Delivrance.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(clients.ordonnance(ORDONNANCE_ID)).thenReturn(new RemoteClients.OrdonnanceData(ORDONNANCE_ID, UUID.randomUUID(), PATIENT_ID, "ACTIVE", LocalDate.now().plusDays(10), List.of(new RemoteClients.LigneData(MEDICAMENT_ID, 2))));
            when(clients.medicament(MEDICAMENT_ID)).thenReturn(new RemoteClients.MedicamentData(MEDICAMENT_ID, "Demo", "Test", new BigDecimal("5.00")));
            when(clients.reserve("PHARMACIE-1", MEDICAMENT_ID, 2)).thenReturn(new RemoteClients.ReservationData(RESERVATION_ID, "RESERVED"));
            when(clients.patient(PATIENT_ID)).thenReturn(new RemoteClients.PatientData(PATIENT_ID, "patient@test", "Patient", "PATIENT", "ASSURE-DEMO-001"));
            when(clients.deliver(ORDONNANCE_ID)).thenReturn(new RemoteClients.OrdonnanceData(ORDONNANCE_ID, UUID.randomUUID(), PATIENT_ID, "DELIVREE", LocalDate.now().plusDays(10), List.of()));
            when(assurance.verify("ASSURE-DEMO-001", ORDONNANCE_ID)).thenReturn(new AssuranceClient.Coverage(true, new BigDecimal("70.00")));
            when(assurance.calculate("ASSURE-DEMO-001", ORDONNANCE_ID, new BigDecimal("10.00"))).thenReturn(new AssuranceClient.Refund("REF-1", new BigDecimal("7.00")));
            when(assurance.cancel("REF-1")).thenReturn(true);
            service = new DelivranceService(repository, clients, assurance, rabbit, failAt);
        }
    }
}
