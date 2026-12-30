package tn.ordolink.medicament;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/medicaments")
public class MedicamentController {
    private final MedicamentRepository repository;
    private final SecretKey jwtKey;
    public MedicamentController(MedicamentRepository repository, @Value("${ordolink.jwt-secret}") String secret) {
        this.repository = repository;
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) throw new IllegalArgumentException("JWT_SECRET must contain at least 32 bytes");
        this.jwtKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping
    public Page<Medicament> search(@RequestParam(defaultValue = "") String q,
                                   @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "page must be >= 0 and size must be between 1 and 100");
        PageRequest request = PageRequest.of(page, size, Sort.by("nom").ascending());
        return q.isBlank() ? repository.findAll(request) : repository.findByNomContainingIgnoreCaseOrCategorieContainingIgnoreCase(q.trim(), q.trim(), request);
    }

    @GetMapping("/{id}")
    public Medicament get(@PathVariable UUID id) { return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Medicament not found")); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Medicament create(@RequestHeader(value = "Authorization", required = false) String authorization, @Valid @RequestBody CreateMedicament request) {
        if (authorization == null || !authorization.startsWith("Bearer ")) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Bearer token required");
        Claims claims;
        try { claims = Jwts.parser().verifyWith(jwtKey).build().parseSignedClaims(authorization.substring(7)).getPayload(); }
        catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired token"); }
        if (!"PHARMACIEN".equals(claims.get("role", String.class))) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "PHARMACIEN role required");
        Set<UUID> interactions = request.interactionsAvec() == null ? Set.of() : new HashSet<>(request.interactionsAvec());
        if (interactions.contains(null)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Interaction ids cannot be null");
        return repository.save(new Medicament(request.nom().trim(), request.categorie().trim(), request.prix(), interactions));
    }

    @GetMapping("/interactions")
    public InteractionResponse interactions(@RequestParam String ids) {
        List<UUID> requested = new ArrayList<>();
        try { for (String value : ids.split(",")) requested.add(UUID.fromString(value.trim())); }
        catch (IllegalArgumentException ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ids must be comma-separated UUIDs"); }
        if (requested.size() < 2) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least two ids are required");
        List<Medicament> found = repository.findAllById(requested);
        if (found.size() != new HashSet<>(requested).size()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "One or more medicaments were not found");
        List<Interaction> pairs = new ArrayList<>();
        for (int i = 0; i < found.size(); i++) for (int j = i + 1; j < found.size(); j++) {
            Medicament a = found.get(i), b = found.get(j);
            if (a.getInteractionsAvec().contains(b.getId()) || b.getInteractionsAvec().contains(a.getId())) pairs.add(new Interaction(a.getId(), a.getNom(), b.getId(), b.getNom()));
        }
        return new InteractionResponse(pairs.isEmpty(), pairs);
    }

    public record CreateMedicament(@NotBlank String nom, @NotBlank String categorie, @NotNull @DecimalMin("0.0") BigDecimal prix, List<UUID> interactionsAvec) {}
    public record Interaction(UUID medicamentId, String medicamentNom, UUID interactionId, String interactionNom) {}
    public record InteractionResponse(boolean compatible, List<Interaction> interactions) {}
}
