package tn.ordolink.patient;

import java.util.Optional;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, UUID> {
    Optional<Utilisateur> findByEmailIgnoreCase(String email);
    List<Utilisateur> findTop10ByRoleAndEmailStartingWithIgnoreCase(Utilisateur.Role role, String email);
}
