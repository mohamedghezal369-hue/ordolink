package tn.ordolink.notification;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class NotificationConfiguration {
    @Bean public TopicExchange ordolinkEventsExchange() { return new TopicExchange("ordolink.events", true, false); }
    @Bean public Queue deliveryNotificationsQueue() { return new Queue("notification.delivrance.confirmee", true); }
    @Bean public Binding deliveryNotificationsBinding(Queue deliveryNotificationsQueue, TopicExchange ordolinkEventsExchange) {
        return BindingBuilder.bind(deliveryNotificationsQueue).to(ordolinkEventsExchange).with("delivrance.confirmee");
    }
}
