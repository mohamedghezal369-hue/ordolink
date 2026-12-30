package tn.ordolink.medicament;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "medicament")
public class Medicament {
    @Id private UUID id;
    @Column(nullable = false) private String nom;
    @Column(nullable = false) private String categorie;
    @Column(nullable = false, precision = 12, scale = 3) private BigDecimal prix;
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "medicament_interaction", joinColumns = @JoinColumn(name = "medicament_id"))
    @Column(name = "interaction_id", nullable = false)
    private Set<UUID> interactionsAvec = new HashSet<>();

    protected Medicament() {}
    public Medicament(String nom, String categorie, BigDecimal prix, Set<UUID> interactionsAvec) {
        this(UUID.randomUUID(), nom, categorie, prix, interactionsAvec);
    }
    public Medicament(UUID id, String nom, String categorie, BigDecimal prix, Set<UUID> interactionsAvec) {
        this.id = id; this.nom = nom; this.categorie = categorie; this.prix = prix;
        if (interactionsAvec != null) this.interactionsAvec = new HashSet<>(interactionsAvec);
    }
    public UUID getId() { return id; }
    public String getNom() { return nom; }
    public String getCategorie() { return categorie; }
    public BigDecimal getPrix() { return prix; }
    public Set<UUID> getInteractionsAvec() { return Set.copyOf(interactionsAvec); }
    public void addInteraction(UUID id) { interactionsAvec.add(id); }
}
