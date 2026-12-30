package tn.ordolink.patient;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final AuthService service;
    private final UtilisateurRepository users;
    public AuthController(AuthService service, UtilisateurRepository users) { this.service = service; this.users = users; }
    @PostMapping("/auth/register") @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) { return UserResponse.from(service.register(request)); }
    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) { return service.login(request); }
    @GetMapping("/patients/{id}")
    public UserResponse getPatient(@PathVariable UUID id) {
        Utilisateur user = users.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (user.getRole() != Utilisateur.Role.PATIENT) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found");
        return UserResponse.from(user);
    }
    @GetMapping("/patients/lookup")
    public UserResponse lookupPatient(@RequestHeader(value = "Authorization", required = false) String authorization, @RequestParam @Email String email) {
        return UserResponse.from(service.lookupPatientByEmail(email, authorization));
    }
    @GetMapping("/patients/search")
    public List<PatientSummary> searchPatients(@RequestHeader(value = "Authorization", required = false) String authorization,
                                               @RequestParam @NotBlank String q) {
        return service.searchPatientsByEmail(q, authorization).stream().map(PatientSummary::from).toList();
    }
    public record RegisterRequest(@NotBlank @Email String email, @NotBlank String password, @NotBlank String nom, @NotNull Utilisateur.Role role, String numeroAssure) {}
    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
    public record LoginResponse(String accessToken, String tokenType, long expiresIn, UUID userId, Utilisateur.Role role) {}
    public record UserResponse(UUID id, String email, String nom, Utilisateur.Role role, String numeroAssure) {
        static UserResponse from(Utilisateur u) { return new UserResponse(u.getId(), u.getEmail(), u.getNom(), u.getRole(), u.getNumeroAssure()); }
    }
    public record PatientSummary(UUID id, String email, String nom) {
        static PatientSummary from(Utilisateur user) { return new PatientSummary(user.getId(), user.getEmail(), user.getNom()); }
    }
}
