package tn.ordolink.stock;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class StockService {
    private final InventoryRepository inventory;
    private final StockReservationRepository reservations;

    public StockService(InventoryRepository inventory, StockReservationRepository reservations) {
        this.inventory = inventory; this.reservations = reservations;
    }

    @Transactional
    public Inventory setInventory(String pharmacyId, String medicationId, int quantity) {
        var current = inventory.lockByItem(pharmacyId, medicationId);
        if (current.isPresent()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Inventory already exists");
        return inventory.save(new Inventory(pharmacyId, medicationId, quantity));
    }

    @Transactional(readOnly = true)
    public Inventory reserveLookup(String pharmacyId, String medicationId) {
        return inventory.findByPharmacyIdAndMedicationId(pharmacyId, medicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory item not found"));
    }

    @Transactional
    public StockReservation reserve(String pharmacyId, String medicationId, int quantity) {
        var item = inventory.lockByItem(pharmacyId, medicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory item not found"));
        if (item.getAvailable() < quantity) throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient stock");
        item.reserve(quantity);
        return reservations.save(new StockReservation(pharmacyId, medicationId, quantity));
    }

    @Transactional
    public StockReservation transition(UUID id, boolean confirm) {
        var reservation = reservations.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation not found"));
        var wanted = confirm ? StockReservation.State.CONFIRMED : StockReservation.State.RELEASED;
        if (reservation.getState() == wanted) return reservation;
        if (reservation.getState() != StockReservation.State.RESERVED)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Reservation is already " + reservation.getState());
        var item = inventory.lockByItem(reservation.getPharmacyId(), reservation.getMedicationId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Inventory item missing"));
        if (confirm) { item.confirm(reservation.getQuantity()); reservation.confirm(); }
        else { item.release(reservation.getQuantity()); reservation.release(); }
        return reservation;
    }

    @Transactional
    public StockReservation compensateConfirmed(UUID id) {
        var reservation = reservations.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation not found"));
        if (reservation.getState() == StockReservation.State.RELEASED) return reservation;
        if (reservation.getState() != StockReservation.State.CONFIRMED)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only confirmed reservations can be compensated");
        var item = inventory.lockByItem(reservation.getPharmacyId(), reservation.getMedicationId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Inventory item missing"));
        item.restoreConfirmed(reservation.getQuantity());
        reservation.release();
        return reservation;
    }
}
