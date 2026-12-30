package tn.ordolink.stock;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;

@Entity
@Table(name = "inventory", uniqueConstraints = @UniqueConstraint(columnNames = {"pharmacyId", "medicationId"}))
public class Inventory {
    @Id @GeneratedValue
    private UUID id;
    private String pharmacyId;
    private String medicationId;
    private int available;
    private int reserved;

    protected Inventory() {}
    public Inventory(String pharmacyId, String medicationId, int available) {
        this.pharmacyId = pharmacyId; this.medicationId = medicationId; this.available = available;
    }
    public String getPharmacyId() { return pharmacyId; }
    public String getMedicationId() { return medicationId; }
    public int getAvailable() { return available; }
    public int getReserved() { return reserved; }
    public void reserve(int quantity) { available -= quantity; reserved += quantity; }
    public void confirm(int quantity) { reserved -= quantity; }
    public void release(int quantity) { reserved -= quantity; available += quantity; }
    public void restoreConfirmed(int quantity) { available += quantity; }
}
