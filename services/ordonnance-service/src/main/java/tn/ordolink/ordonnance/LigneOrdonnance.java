package tn.ordolink.ordonnance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "ligne_ordonnance")
public class LigneOrdonnance {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "ordonnance_id", nullable = false) private Ordonnance ordonnance;
    @Column(nullable = false) private UUID medicamentId;
    @Column(nullable = false) private int quantite;

    protected LigneOrdonnance() {}
    LigneOrdonnance(Ordonnance ordonnance, UUID medicamentId, int quantite) { this.ordonnance = ordonnance; this.medicamentId = medicamentId; this.quantite = quantite; }
    public UUID getId() { return id; }
    public UUID getMedicamentId() { return medicamentId; }
    public int getQuantite() { return quantite; }
}
