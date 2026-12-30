package tn.ordolink.delivrance;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DelivranceRepository extends JpaRepository<Delivrance, UUID> {
    Optional<Delivrance> findByOrdonnanceId(UUID ordonnanceId);
}
