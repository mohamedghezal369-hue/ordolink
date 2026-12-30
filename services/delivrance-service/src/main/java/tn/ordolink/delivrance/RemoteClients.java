package tn.ordolink.delivrance;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
class RemoteClients {
    private final RestTemplate http;
    private final String ordonnanceUrl, patientUrl, medicamentUrl, stockUrl;
    RemoteClients(RestTemplateBuilder builder,
                  @Value("${ordolink.ordonnances-url}") String ordonnanceUrl,
                  @Value("${ordolink.patients-url}") String patientUrl,
                  @Value("${ordolink.medicaments-url}") String medicamentUrl,
                  @Value("${ordolink.stock-url}") String stockUrl) {
        this.http = builder.setConnectTimeout(Duration.ofSeconds(3)).setReadTimeout(Duration.ofSeconds(7)).build();
        this.ordonnanceUrl = ordonnanceUrl; this.patientUrl = patientUrl; this.medicamentUrl = medicamentUrl; this.stockUrl = stockUrl;
    }
    OrdonnanceData ordonnance(UUID id) { return http.getForObject(ordonnanceUrl + "/api/v1/ordonnances/" + id, OrdonnanceData.class); }
    OrdonnanceData deliver(UUID id) { return http.postForObject(ordonnanceUrl + "/api/v1/ordonnances/" + id + "/deliver", null, OrdonnanceData.class); }
    PatientData patient(UUID id) { return http.getForObject(patientUrl + "/api/v1/patients/" + id, PatientData.class); }
    MedicamentData medicament(UUID id) { return http.getForObject(medicamentUrl + "/api/v1/medicaments/" + id, MedicamentData.class); }
    ReservationData reserve(String pharmacyId, UUID medicamentId, int quantity) {
        return http.postForObject(stockUrl + "/api/v1/stock/reservations", new ReservationRequest(pharmacyId, medicamentId.toString(), quantity), ReservationData.class);
    }
    void confirm(UUID id) { http.postForEntity(stockUrl + "/api/v1/stock/reservations/" + id + "/confirm", null, Object.class); }
    void release(UUID id) { http.postForEntity(stockUrl + "/api/v1/stock/reservations/" + id + "/release", null, Object.class); }
    void compensateConfirmed(UUID id) { http.postForEntity(stockUrl + "/api/v1/stock/reservations/" + id + "/compensate-confirm", null, Object.class); }
    record OrdonnanceData(UUID id, UUID medecinId, UUID patientId, String statut, LocalDate dateExpiration, List<LigneData> lignes) {}
    record LigneData(UUID medicamentId, int quantite) {}
    record PatientData(UUID id, String email, String nom, String role, String numeroAssure) {}
    record MedicamentData(UUID id, String nom, String categorie, BigDecimal prix) {}
    record ReservationRequest(String pharmacyId, String medicationId, int quantity) {}
    record ReservationData(UUID id, String state) {}
}
