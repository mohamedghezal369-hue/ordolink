package tn.ordolink.ordonnance;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "ordonnance")
public class Ordonnance {
    @Id private UUID id;
    @Column(nullable = false) private UUID medecinId;
    @Column(nullable = false) private UUID patientId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Statut statut;
    @Column(nullable = false) private LocalDate dateEmission;
    @Column(nullable = false) private LocalDate dateExpiration;
    @OneToMany(mappedBy = "ordonnance", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<LigneOrdonnance> lignes = new ArrayList<>();

    protected Ordonnance() {}
    public Ordonnance(UUID medecinId, UUID patientId, LocalDate dateEmission, LocalDate dateExpiration) {
        this.id = UUID.randomUUID(); this.medecinId = medecinId; this.patientId = patientId;
        this.statut = Statut.ACTIVE; this.dateEmission = dateEmission; this.dateExpiration = dateExpiration;
    }
    public void addLigne(UUID medicamentId, int quantite) { lignes.add(new LigneOrdonnance(this, medicamentId, quantite)); }
    public UUID getId() { return id; }
    public UUID getMedecinId() { return medecinId; }
    public UUID getPatientId() { return patientId; }
    public Statut getStatut() { return statut; }
    public LocalDate getDateEmission() { return dateEmission; }
    public LocalDate getDateExpiration() { return dateExpiration; }
    public List<LigneOrdonnance> getLignes() { return List.copyOf(lignes); }
    public void setStatut(Statut statut) { this.statut = statut; }
    public enum Statut { ACTIVE, DELIVREE, EXPIREE }
}
