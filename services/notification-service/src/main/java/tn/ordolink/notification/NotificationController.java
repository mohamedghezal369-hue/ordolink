package tn.ordolink.notification;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationStore store;
    public NotificationController(NotificationStore store) { this.store = store; }
    @GetMapping public List<NotificationStore.Notification> recent() { return store.recent(); }
}
