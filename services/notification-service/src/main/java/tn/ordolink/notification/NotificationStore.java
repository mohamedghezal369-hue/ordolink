package tn.ordolink.notification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.springframework.stereotype.Component;

@Component
public class NotificationStore {
    private static final int MAX_NOTIFICATIONS = 100;
    private final ConcurrentLinkedDeque<Notification> notifications = new ConcurrentLinkedDeque<>();
    public void add(DeliveryEvent event) {
        notifications.addFirst(new Notification(UUID.randomUUID(), event.delivranceId(), event.ordonnanceId(), event.patientId(),
                "DELIVRANCE_CONFIRMED", "Email/SMS simulé: délivrance confirmée pour l'ordonnance " + event.ordonnanceId(),
                event.montantTotal(), event.montantRembourse(), Instant.now()));
        while (notifications.size() > MAX_NOTIFICATIONS) notifications.pollLast();
    }
    public List<Notification> recent() { return new ArrayList<>(notifications); }
    public record DeliveryEvent(UUID delivranceId, UUID ordonnanceId, UUID patientId, java.math.BigDecimal montantTotal, java.math.BigDecimal montantRembourse) {}
    public record Notification(UUID id, UUID delivranceId, UUID ordonnanceId, UUID patientId, String type, String message,
                               java.math.BigDecimal montantTotal, java.math.BigDecimal montantRembourse, Instant createdAt) {}
}
