package tn.ordolink.medicament;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicamentRepository extends JpaRepository<Medicament, UUID> {
    Page<Medicament> findByNomContainingIgnoreCaseOrCategorieContainingIgnoreCase(String nom, String categorie, Pageable pageable);
}
