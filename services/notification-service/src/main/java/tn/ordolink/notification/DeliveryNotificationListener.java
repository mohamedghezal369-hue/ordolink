package tn.ordolink.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class DeliveryNotificationListener {
    private static final Logger log = LoggerFactory.getLogger(DeliveryNotificationListener.class);
    private final ObjectMapper mapper;
    private final NotificationStore store;
    public DeliveryNotificationListener(ObjectMapper mapper, NotificationStore store) { this.mapper = mapper; this.store = store; }

    @RabbitListener(queues = "notification.delivrance.confirmee")
    public void onDeliveryConfirmed(Message message) throws Exception {
        NotificationStore.DeliveryEvent event = mapper.readValue(message.getBody(), NotificationStore.DeliveryEvent.class);
        store.add(event);
        log.info("Simulated email/SMS sent: deliveryId={} ordonnanceId={} patientId={} total={} reimbursed={}",
                event.delivranceId(), event.ordonnanceId(), event.patientId(), event.montantTotal(), event.montantRembourse());
    }
}
