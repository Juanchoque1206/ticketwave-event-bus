package com.ticketwave.infrastructure.bus;

import com.ticketwave.domain.bus.EventBus;
import com.ticketwave.domain.bus.EventHandler;
import com.ticketwave.domain.events.DomainEvent;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Production transport backed by RabbitMQ. Published events are sent to a topic
 * exchange and consumed through a bound queue so that every instance of the
 * monolith reacts to them. Used when the rabbitmq profile is active.
 */
public class RabbitMQEventBusAdapter implements EventBus {

    private static final Logger log = LoggerFactory.getLogger(RabbitMQEventBusAdapter.class);

    public static final String EXCHANGE = "ticketwave.events";
    public static final String QUEUE = "ticketwave.events.all";
    public static final String ROUTING_KEY = "#";

    private final RabbitTemplate rabbitTemplate;
    private final AmqpAdmin amqpAdmin;
    private final Map<Class<?>, List<Consumer<DomainEvent>>> handlers = new ConcurrentHashMap<>();

    public RabbitMQEventBusAdapter(RabbitTemplate rabbitTemplate, AmqpAdmin amqpAdmin) {
        this.rabbitTemplate = rabbitTemplate;
        this.amqpAdmin = amqpAdmin;
    }

    @PostConstruct
    void declareTopology() {
        if (amqpAdmin == null) {
            return;
        }
        TopicExchange exchange = new TopicExchange(EXCHANGE, true, false);
        Queue queue = new Queue(QUEUE, true);
        Binding binding = BindingBuilder.bind(queue).to(exchange).with(ROUTING_KEY);
        amqpAdmin.declareExchange(exchange);
        amqpAdmin.declareQueue(queue);
        amqpAdmin.declareBinding(binding);
        log.info("RabbitMQ topology declared: exchange={}, queue={}, routingKey={}", EXCHANGE, QUEUE, ROUTING_KEY);
    }

    @Override
    public void publish(DomainEvent event) {
        String routingKey = event.getClass().getSimpleName();
        log.debug("Publishing event to RabbitMQ: type={}, id={}, exchange={}, routingKey={}",
                routingKey, event.id(), EXCHANGE, routingKey);
        rabbitTemplate.convertAndSend(EXCHANGE, routingKey, event);
    }

    @RabbitListener(queues = QUEUE)
    public void onMessage(DomainEvent event) {
        log.debug("Received event from RabbitMQ: type={}, id={}", event.getClass().getSimpleName(), event.id());
        List<Consumer<DomainEvent>> consumers = handlers.getOrDefault(event.getClass(), List.of());
        log.debug("Dispatching to {} handler(s) for type={}", consumers.size(), event.getClass().getSimpleName());
        for (Consumer<DomainEvent> consumer : consumers) {
            consumer.accept(event);
        }
    }

    @Override
    public <E extends DomainEvent> void subscribe(Class<E> eventType, EventHandler<E> handler) {
        handlers.computeIfAbsent(eventType, k -> new CopyOnWriteArrayList<>())
                .add(event -> handler.handle(eventType.cast(event)));
    }
}