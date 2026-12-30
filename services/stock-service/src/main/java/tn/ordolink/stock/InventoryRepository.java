package tn.ordolink.stock;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryRepository extends JpaRepository<Inventory, UUID> {
    Optional<Inventory> findByPharmacyIdAndMedicationId(String pharmacyId, String medicationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inventory i where i.pharmacyId = :pharmacy and i.medicationId = :medication")
    Optional<Inventory> lockByItem(@Param("pharmacy") String pharmacyId, @Param("medication") String medicationId);
}
