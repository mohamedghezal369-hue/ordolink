package tn.ordolink.delivrance;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "delivrance", uniqueConstraints = @UniqueConstraint(name = "uk_delivrance_ordonnance", columnNames = "ordonnance_id"))
public class Delivrance {
    @Id private UUID id;
    @Column(name = "ordonnance_id", nullable = false, unique = true) private UUID ordonnanceId;
    @Column(nullable = false) private String pharmacieId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Statut statut;
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "delivrance_reservation", joinColumns = @JoinColumn(name = "delivrance_id"))
    @Column(name = "reservation_id", nullable = false)
    private Set<UUID> reservationIds = new HashSet<>();
    private String remboursementId;
    @Column(nullable = false, precision = 12, scale = 2) private BigDecimal montantTotal = BigDecimal.ZERO;
    @Column(nullable = false, precision = 12, scale = 2) private BigDecimal montantRembourse = BigDecimal.ZERO;
    private String motifEchec;

    protected Delivrance() {}
    public Delivrance(UUID ordonnanceId, String pharmacieId) { this.id = UUID.randomUUID(); this.ordonnanceId = ordonnanceId; this.pharmacieId = pharmacieId; this.statut = Statut.EN_ATTENTE; }
    public void addReservation(UUID id) { reservationIds.add(id); }
    public UUID getId() { return id; }
    public UUID getOrdonnanceId() { return ordonnanceId; }
    public String getPharmacieId() { return pharmacieId; }
    public Statut getStatut() { return statut; }
    public Set<UUID> getReservationIds() { return Set.copyOf(reservationIds); }
    public String getRemboursementId() { return remboursementId; }
    public BigDecimal getMontantTotal() { return montantTotal; }
    public BigDecimal getMontantRembourse() { return montantRembourse; }
    public String getMotifEchec() { return motifEchec; }
    public void setMontantTotal(BigDecimal amount) { montantTotal = amount; }
    public void setRefund(String id, BigDecimal amount) { remboursementId = id; montantRembourse = amount; }
    public void setStatut(Statut status) { statut = status; }
    public void setMotifEchec(String reason) { motifEchec = reason; }
    public enum Statut { EN_ATTENTE, CONFIRMEE, ANNULEE, A_TRAITER_MANUELLEMENT }
}
