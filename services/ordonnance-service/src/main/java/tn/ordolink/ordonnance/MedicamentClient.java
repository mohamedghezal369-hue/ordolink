package tn.ordolink.ordonnance;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class MedicamentClient {
    private final RestTemplate http;
    private final String baseUrl;
    public MedicamentClient(RestTemplateBuilder builder, @Value("${ordolink.medicament-service-url}") String baseUrl) {
        this.http = builder.setConnectTimeout(Duration.ofSeconds(3)).setReadTimeout(Duration.ofSeconds(5)).build();
        this.baseUrl = baseUrl;
    }
    public void verifyNoInteractions(List<UUID> ids) {
        String endpoint;
        if (ids.size() == 1) endpoint = baseUrl + "/api/v1/medicaments/" + ids.get(0);
        else endpoint = UriComponentsBuilder.fromUriString(baseUrl + "/api/v1/medicaments/interactions")
                .queryParam("ids", String.join(",", ids.stream().map(UUID::toString).toList())).build().toUriString();
        try {
            if (ids.size() == 1) http.getForEntity(endpoint, Object.class);
            else {
                InteractionResponse response = http.getForObject(endpoint, InteractionResponse.class);
                if (response == null) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Empty response from medicament-service");
                if (!response.compatible()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Medicaments have known interactions");
            }
        } catch (HttpStatusCodeException ex) {
            if (ex.getStatusCode().is4xxClientError()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown medicament id");
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "medicament-service request failed");
        } catch (ResourceAccessException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "medicament-service is unavailable");
        }
    }
    private record InteractionResponse(boolean compatible, List<Object> interactions) {}
}
