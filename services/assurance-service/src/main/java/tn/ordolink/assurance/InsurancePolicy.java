package tn.ordolink.assurance;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "insurance_policy")
public class InsurancePolicy {
    @Id
    private String numeroAssure;
    private boolean active;
    private BigDecimal tauxRemboursement;

    protected InsurancePolicy() {}

    public String getNumeroAssure() { return numeroAssure; }
    public boolean isActive() { return active; }
    public BigDecimal getTauxRemboursement() { return tauxRemboursement; }
}
