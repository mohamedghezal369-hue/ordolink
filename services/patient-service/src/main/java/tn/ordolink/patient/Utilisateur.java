package tn.ordolink.patient;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "utilisateur")
public class Utilisateur {
    @Id
    private UUID id;
    @Column(nullable = false, unique = true)
    private String email;
    @Column(nullable = false)
    private String passwordHash;
    @Column(nullable = false)
    private String nom;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;
    private String numeroAssure;

    protected Utilisateur() {}
    public Utilisateur(String email, String passwordHash, String nom, Role role, String numeroAssure) {
        this.id = UUID.randomUUID(); this.email = email; this.passwordHash = passwordHash;
        this.nom = nom; this.role = role; this.numeroAssure = numeroAssure;
    }
    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getNom() { return nom; }
    public Role getRole() { return role; }
    public String getNumeroAssure() { return numeroAssure; }
    public enum Role { MEDECIN, PHARMACIEN, PATIENT }
}
