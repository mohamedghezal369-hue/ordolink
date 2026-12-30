package tn.ordolink.ordonnance;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrdonnanceService {
    private final OrdonnanceRepository repository;
    private final MedicamentClient medicamentClient;
    public OrdonnanceService(OrdonnanceRepository repository, MedicamentClient medicamentClient) { this.repository = repository; this.medicamentClient = medicamentClient; }

    @Transactional
    public Ordonnance create(UUID medecinId, OrdonnanceController.CreateRequest request) {
        if (!request.dateExpiration().isAfter(LocalDate.now())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dateExpiration must be in the future");
        List<UUID> ids = request.lignes().stream().map(OrdonnanceController.LigneRequest::medicamentId).distinct().toList();
        medicamentClient.verifyNoInteractions(ids);
        Ordonnance ordonnance = new Ordonnance(medecinId, request.patientId(), LocalDate.now(), request.dateExpiration());
        request.lignes().forEach(line -> ordonnance.addLigne(line.medicamentId(), line.quantite()));
        return repository.save(ordonnance);
    }
    @Transactional(readOnly = true)
    public Ordonnance get(UUID id) { return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ordonnance not found")); }
    @Transactional(readOnly = true)
    public List<Ordonnance> byPatient(UUID patientId) { return repository.findByPatientIdOrderByDateEmissionDesc(patientId); }
    @Transactional(readOnly = true)
    public List<Ordonnance> searchByIdPrefix(String prefix) { return repository.searchByIdPrefix(prefix.trim()); }
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public Ordonnance deliver(UUID id) {
        Ordonnance ordonnance = repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ordonnance not found"));
        if (ordonnance.getStatut() == Ordonnance.Statut.DELIVREE) return ordonnance;
        if (ordonnance.getStatut() == Ordonnance.Statut.EXPIREE || ordonnance.getDateExpiration().isBefore(LocalDate.now())) {
            ordonnance.setStatut(Ordonnance.Statut.EXPIREE);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ordonnance is expired");
        }
        ordonnance.setStatut(Ordonnance.Statut.DELIVREE);
        return ordonnance;
    }
}
