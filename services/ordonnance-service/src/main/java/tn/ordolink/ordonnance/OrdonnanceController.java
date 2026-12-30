package tn.ordolink.ordonnance;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/ordonnances")
public class OrdonnanceController {
    private final OrdonnanceService service;
    private final SecretKey jwtKey;
    public OrdonnanceController(OrdonnanceService service, @Value("${ordolink.jwt-secret}") String secret) {
        this.service = service;
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) throw new IllegalArgumentException("JWT_SECRET must contain at least 32 bytes");
        this.jwtKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrdonnanceResponse create(@RequestHeader(value = "Authorization", required = false) String authorization,
                                     @Valid @RequestBody CreateRequest request) {
        Claims claims = requireClaims(authorization);
        if (!"MEDECIN".equals(claims.get("role", String.class))) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "MEDECIN role required");
        UUID medecinId;
        try { medecinId = UUID.fromString(claims.getSubject()); }
        catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid token subject"); }
        return OrdonnanceResponse.from(service.create(medecinId, request));
    }

    @GetMapping("/{id}")
    public OrdonnanceResponse get(@PathVariable UUID id, @RequestHeader(value = "Authorization", required = false) String authorization,
                                  @RequestHeader(value = "X-User-Id", required = false) String userId) {
        Ordonnance ordonnance = service.get(id);
        enforcePatientOwnership(authorization, userId, ordonnance.getPatientId());
        return OrdonnanceResponse.from(ordonnance);
    }

    @GetMapping
    public List<OrdonnanceResponse> byPatient(@RequestParam UUID patientId,
                                               @RequestHeader(value = "Authorization", required = false) String authorization,
                                               @RequestHeader(value = "X-User-Id", required = false) String userId) {
        enforcePatientOwnership(authorization, userId, patientId);
        return service.byPatient(patientId).stream().map(OrdonnanceResponse::from).toList();
    }

    @GetMapping("/search")
    public List<OrdonnanceResponse> search(@RequestHeader(value = "Authorization", required = false) String authorization,
                                           @RequestParam String q) {
        Claims claims = requireClaims(authorization);
        String role = claims.get("role", String.class);
        if (!"MEDECIN".equals(role) && !"PHARMACIEN".equals(role)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "MEDECIN or PHARMACIEN role required");
        if (q == null || q.trim().isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter at least one character of the ordonnance id");
        return service.searchByIdPrefix(q).stream().map(OrdonnanceResponse::from).toList();
    }

    @PostMapping("/{id}/deliver")
    public OrdonnanceResponse deliver(@PathVariable UUID id) { return OrdonnanceResponse.from(service.deliver(id)); }

    private void enforcePatientOwnership(String authorization, String userId, UUID patientId) {
        if (authorization == null) return; // Internal service-to-service reads are allowed; the gateway authenticates public calls.
        Claims claims = requireClaims(authorization);
        if ("PATIENT".equals(claims.get("role", String.class))) {
            if (userId == null || !userId.equals(claims.getSubject()) || !patientId.toString().equals(userId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Patients may only read their own ordonnances");
            }
        }
    }
    private Claims requireClaims(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Bearer token required");
        try { return Jwts.parser().verifyWith(jwtKey).build().parseSignedClaims(authorization.substring(7)).getPayload(); }
        catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired token"); }
    }

    public record CreateRequest(@NotNull UUID patientId, @NotNull LocalDate dateExpiration, @NotEmpty List<@Valid LigneRequest> lignes) {}
    public record LigneRequest(@NotNull UUID medicamentId, @Min(1) int quantite) {}
    public record LigneResponse(UUID medicamentId, int quantite) {}
    public record OrdonnanceResponse(UUID id, UUID medecinId, UUID patientId, Ordonnance.Statut statut,
                                     LocalDate dateEmission, LocalDate dateExpiration, List<LigneResponse> lignes) {
        static OrdonnanceResponse from(Ordonnance o) {
            return new OrdonnanceResponse(o.getId(), o.getMedecinId(), o.getPatientId(), o.getStatut(), o.getDateEmission(), o.getDateExpiration(),
                    o.getLignes().stream().map(line -> new LigneResponse(line.getMedicamentId(), line.getQuantite())).toList());
        }
    }
}
