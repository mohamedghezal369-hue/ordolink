package tn.ordolink.stock;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "stock_reservation")
public class StockReservation {
    public enum State { RESERVED, CONFIRMED, RELEASED }
    @Id private UUID id;
    private String pharmacyId;
    private String medicationId;
    private int quantity;
    @Enumerated(EnumType.STRING) private State state;

    protected StockReservation() {}
    public StockReservation(String pharmacyId, String medicationId, int quantity) {
        this.id = UUID.randomUUID(); this.pharmacyId = pharmacyId; this.medicationId = medicationId;
        this.quantity = quantity; this.state = State.RESERVED;
    }
    public UUID getId() { return id; }
    public String getPharmacyId() { return pharmacyId; }
    public String getMedicationId() { return medicationId; }
    public int getQuantity() { return quantity; }
    public State getState() { return state; }
    public void confirm() { state = State.CONFIRMED; }
    public void release() { state = State.RELEASED; }
}
