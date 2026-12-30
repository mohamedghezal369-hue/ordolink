package tn.ordolink.delivrance;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DelivranceEventsConfiguration {
    @Bean TopicExchange ordolinkEventsExchange() { return new TopicExchange("ordolink.events", true, false); }
    @Bean Jackson2JsonMessageConverter jacksonMessageConverter() { return new Jackson2JsonMessageConverter(); }
}
