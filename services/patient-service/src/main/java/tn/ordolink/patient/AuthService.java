package tn.ordolink.patient;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;

@Service
public class AuthService {
    private final UtilisateurRepository users;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecretKey key;
    public AuthService(UtilisateurRepository users, @Value("${ordolink.jwt-secret}") String secret) {
        this.users = users;
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) throw new IllegalArgumentException("JWT_SECRET must contain at least 32 bytes");
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
    public Utilisateur register(AuthController.RegisterRequest request) {
        if (users.findByEmailIgnoreCase(request.email()).isPresent()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        return users.save(new Utilisateur(request.email().trim().toLowerCase(), encoder.encode(request.password()), request.nom(), request.role(), request.numeroAssure()));
    }
    public AuthController.LoginResponse login(AuthController.LoginRequest request) {
        Utilisateur user = users.findByEmailIgnoreCase(request.email()).filter(u -> encoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        Instant expiry = Instant.now().plusSeconds(3600);
        String token = Jwts.builder().subject(user.getId().toString()).claim("role", user.getRole().name())
                .issuedAt(new Date()).expiration(Date.from(expiry)).signWith(key).compact();
        return new AuthController.LoginResponse(token, "Bearer", 3600, user.getId(), user.getRole());
    }
    public Utilisateur lookupPatientByEmail(String email, String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Bearer token required");
        Claims claims;
        try { claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(authorization.substring(7)).getPayload(); }
        catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired token"); }
        if (!"MEDECIN".equals(claims.get("role", String.class))) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "MEDECIN role required");
        Utilisateur user = users.findByEmailIgnoreCase(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found"));
        if (user.getRole() != Utilisateur.Role.PATIENT) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found");
        return user;
    }
    public List<Utilisateur> searchPatientsByEmail(String prefix, String authorization) {
        if (prefix == null || prefix.trim().length() < 2) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter at least two email characters");
        if (authorization == null || !authorization.startsWith("Bearer ")) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Bearer token required");
        Claims claims;
        try { claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(authorization.substring(7)).getPayload(); }
        catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired token"); }
        if (!"MEDECIN".equals(claims.get("role", String.class))) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "MEDECIN role required");
        return users.findTop10ByRoleAndEmailStartingWithIgnoreCase(Utilisateur.Role.PATIENT, prefix.trim());
    }
}
