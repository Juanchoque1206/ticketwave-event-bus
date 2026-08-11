package com.ticketwave.config;

import com.ticketwave.domain.bus.EventBus;
import com.ticketwave.infrastructure.bus.InMemoryEventBus;
import com.ticketwave.infrastructure.bus.RabbitMQEventBusAdapter;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import tools.jackson.databind.json.JsonMapper;

/**
 * Selects the EventBus transport without the domain code knowing anything about
 * infrastructure: RabbitMQ for production, in-memory everywhere else.
 */
@Configuration
public class EventBusConfig {

    @Bean
    @Profile("!rabbitmq")
    public EventBus inMemoryEventBus() {
        return new InMemoryEventBus();
    }

    @Bean
    @Profile("rabbitmq")
    public EventBus rabbitMqEventBus(RabbitTemplate rabbitTemplate, AmqpAdmin amqpAdmin) {
        return new RabbitMQEventBusAdapter(rabbitTemplate, amqpAdmin);
    }

    @Bean
    @Profile("rabbitmq")
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter(domainEventObjectMapper());
    }

    /**
     * Plain JSON mapper. The concrete DomainEvent record is inferred on the
     * consumer side from the {@code __TypeId__} header added by
     * {@link JacksonJsonMessageConverter}, so no polymorphic default typing is
     * needed (default typing would otherwise wrap every scalar field and be
     * rejected by a subtype validator).
     */
    private static JsonMapper domainEventObjectMapper() {
        return JsonMapper.builder().build();
    }
}