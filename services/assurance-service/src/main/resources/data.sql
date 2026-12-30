INSERT INTO insurance_policy (numero_assure, active, taux_remboursement)
VALUES ('ASSURE-DEMO-001', TRUE, 70.00)
ON CONFLICT (numero_assure) DO NOTHING;
