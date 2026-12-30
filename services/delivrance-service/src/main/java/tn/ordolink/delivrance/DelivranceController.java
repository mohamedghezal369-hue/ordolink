package tn.ordolink.delivrance;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/delivrances")
public class DelivranceController {
    private final DelivranceService service;
    private final SecretKey jwtKey;
    public DelivranceController(DelivranceService service, @Value("${JWT_SECRET:ordolink-local-demo-secret-key-change-before-deployment}") String secret) {
        this.service = service;
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) throw new IllegalArgumentException("JWT_SECRET must contain at least 32 bytes");
        this.jwtKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping
    public ResponseEntity<Delivrance> create(@RequestHeader(value = "Authorization", required = false) String authorization,
                                             @Valid @RequestBody CreateRequest request) {
        requirePharmacien(authorization);
        Delivrance result = service.deliver(request.ordonnanceId(), request.pharmacieId());
        return result.getStatut() == Delivrance.Statut.A_TRAITER_MANUELLEMENT
                ? ResponseEntity.accepted().body(result) : ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public Delivrance get(@RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable UUID id) {
        Claims claims = requireAuthenticated(authorization);
        if (!"PHARMACIEN".equals(claims.get("role", String.class)) && !"MEDECIN".equals(claims.get("role", String.class))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "PHARMACIEN or MEDECIN role required");
        }
        return service.get(id);
    }

    @GetMapping
    public Delivrance getByOrdonnance(@RequestHeader(value = "Authorization", required = false) String authorization,
                                      @RequestParam UUID ordonnanceId) {
        Claims claims = requireAuthenticated(authorization);
        String role = claims.get("role", String.class);
        if (!"PHARMACIEN".equals(role) && !"MEDECIN".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "PHARMACIEN or MEDECIN role required");
        }
        return service.getByOrdonnance(ordonnanceId);
    }

    @GetMapping(params = "patientId")
    public List<Delivrance> byPatient(@RequestHeader(value = "Authorization", required = false) String authorization,
                                      @RequestHeader(value = "X-User-Id", required = false) String userId,
                                      @RequestParam UUID patientId) {
        Claims claims = requireAuthenticated(authorization);
        if (!"PATIENT".equals(claims.get("role", String.class)) || userId == null
                || !userId.equals(claims.getSubject()) || !patientId.toString().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Patients may only read their own deliveries");
        }
        return service.byPatient(patientId);
    }

    private void requirePharmacien(String authorization) {
        Claims claims = requireAuthenticated(authorization);
        if (!"PHARMACIEN".equals(claims.get("role", String.class))) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "PHARMACIEN role required");
    }
    private Claims requireAuthenticated(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Bearer token required");
        Claims claims;
        try { claims = Jwts.parser().verifyWith(jwtKey).build().parseSignedClaims(authorization.substring(7)).getPayload(); }
        catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired token"); }
        return claims;
    }
    public record CreateRequest(@NotNull UUID ordonnanceId, @NotBlank String pharmacieId) {}
}
