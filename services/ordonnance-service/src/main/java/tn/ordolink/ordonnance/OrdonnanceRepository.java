package tn.ordolink.ordonnance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrdonnanceRepository extends JpaRepository<Ordonnance, UUID> {
    List<Ordonnance> findByPatientIdOrderByDateEmissionDesc(UUID patientId);
    @Query(value = "SELECT * FROM ordonnance WHERE LOWER(CAST(id AS VARCHAR)) LIKE LOWER(CONCAT(:prefix, '%')) ORDER BY date_emission DESC LIMIT 10", nativeQuery = true)
    List<Ordonnance> searchByIdPrefix(@Param("prefix") String prefix);
}
