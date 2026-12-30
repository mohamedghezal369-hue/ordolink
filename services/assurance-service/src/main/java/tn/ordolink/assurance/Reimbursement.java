package tn.ordolink.assurance;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "reimbursement")
public class Reimbursement {
    @Id
    private String remboursementId;
    private String numeroAssure;
    private String ordonnanceId;
    private BigDecimal montantRembourse;
    private boolean cancelled;

    protected Reimbursement() {}

    public Reimbursement(String id, String numeroAssure, String ordonnanceId, BigDecimal montant) {
        this.remboursementId = id;
        this.numeroAssure = numeroAssure;
        this.ordonnanceId = ordonnanceId;
        this.montantRembourse = montant;
        this.cancelled = false;
    }

    public String getRemboursementId() { return remboursementId; }
    public BigDecimal getMontantRembourse() { return montantRembourse; }
    public boolean isCancelled() { return cancelled; }
    public void cancel() { this.cancelled = true; }
}
