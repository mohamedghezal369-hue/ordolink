package tn.ordolink.patient;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DemoData implements CommandLineRunner {
    private final UtilisateurRepository users;
    public DemoData(UtilisateurRepository users) { this.users = users; }
    @Override public void run(String... args) {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        seed("medecin@ordolink.tn", "medecin", "Dr Demo", Utilisateur.Role.MEDECIN, null, encoder);
        seed("pharmacien@ordolink.tn", "pharmacien", "Pharmacien Demo", Utilisateur.Role.PHARMACIEN, null, encoder);
        seed("patient@ordolink.tn", "patient", "Patient Demo", Utilisateur.Role.PATIENT, "ASSURE-DEMO-001", encoder);
    }
    private void seed(String email, String password, String nom, Utilisateur.Role role, String numero, BCryptPasswordEncoder encoder) {
        if (users.findByEmailIgnoreCase(email).isEmpty()) users.save(new Utilisateur(email, encoder.encode(password), nom, role, numero));
    }
}
