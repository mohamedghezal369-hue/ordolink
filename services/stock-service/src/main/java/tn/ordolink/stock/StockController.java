package tn.ordolink.stock;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stock")
public class StockController {
    private final StockService service;
    public StockController(StockService service) { this.service = service; }

    @PostMapping("/inventory")
    @ResponseStatus(HttpStatus.CREATED)
    public Inventory createInventory(@Valid @RequestBody InventoryRequest request) {
        return service.setInventory(request.pharmacyId(), request.medicationId(), request.quantity());
    }

    @GetMapping("/inventory/{pharmacyId}/{medicationId}")
    public Inventory getInventory(@PathVariable String pharmacyId, @PathVariable String medicationId) {
        return service.reserveLookup(pharmacyId, medicationId);
    }

    @PostMapping("/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public StockReservation reserve(@Valid @RequestBody ReservationRequest request) {
        return service.reserve(request.pharmacyId(), request.medicationId(), request.quantity());
    }

    @PostMapping("/reservations/{id}/confirm")
    public StockReservation confirm(@PathVariable UUID id) { return service.transition(id, true); }

    @PostMapping("/reservations/{id}/release")
    public StockReservation release(@PathVariable UUID id) { return service.transition(id, false); }

    @PostMapping("/reservations/{id}/compensate-confirm")
    public StockReservation compensateConfirm(@PathVariable UUID id) { return service.compensateConfirmed(id); }

    public record InventoryRequest(@NotBlank String pharmacyId, @NotBlank String medicationId, @Min(0) int quantity) {}
    public record ReservationRequest(@NotBlank String pharmacyId, @NotBlank String medicationId, @Min(1) int quantity) {}
}
