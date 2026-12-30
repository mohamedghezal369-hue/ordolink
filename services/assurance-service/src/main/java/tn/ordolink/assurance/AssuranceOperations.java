package tn.ordolink.assurance;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssuranceOperations {
    private final InsurancePolicyRepository policies;
    private final ReimbursementRepository reimbursements;

    public AssuranceOperations(InsurancePolicyRepository policies, ReimbursementRepository reimbursements) {
        this.policies = policies;
        this.reimbursements = reimbursements;
    }

    public InsurancePolicy requirePolicy(String numeroAssure) {
        return policies.findById(numeroAssure)
                .orElseThrow(() -> new AssuranceFaultException("AssureInconnuFault", "Assuré inconnu"));
    }

    @Transactional
    public Reimbursement calculate(String numeroAssure, String ordonnanceId, BigDecimal total) {
        var policy = requirePolicy(numeroAssure);
        if (!policy.isActive()) {
            throw new AssuranceFaultException("OrdonnanceNonCouverteFault", "Couverture inactive");
        }
        if (total == null || total.signum() < 0) {
            throw new IllegalArgumentException("montantTotal must be non-negative");
        }
        var amount = total.multiply(policy.getTauxRemboursement()).movePointLeft(2)
                .setScale(2, java.math.RoundingMode.HALF_UP);
        return reimbursements.save(new Reimbursement(UUID.randomUUID().toString(), numeroAssure, ordonnanceId, amount));
    }

    @Transactional
    public boolean cancel(String id) {
        return reimbursements.findById(id).map(item -> {
            item.cancel();
            return true;
        }).orElse(false);
    }
}
