package com.ticketwave.infrastructure.controller;

import com.ticketwave.domain.bus.EventBus;
import com.ticketwave.domain.events.*;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Test-only controller to publish and observe domain events via the EventBus.
 * Active only when the "local" profile is enabled.
 */
@RestController
@RequestMapping("/api/test/events")
@Profile("local")
public class EventBusTestController {

    private static final Logger log = LoggerFactory.getLogger(EventBusTestController.class);

    private final EventBus eventBus;
    private final List<Map<String, Object>> receivedEvents = new CopyOnWriteArrayList<>();

    public EventBusTestController(EventBus eventBus) {
        this.eventBus = eventBus;
    }

    @PostConstruct
    void subscribeToAllEvents() {
        eventBus.subscribe(EventCreated.class, event -> {
            log.info(">> Received EventCreated: id={}, name={}, city={}", event.id(), event.name(), event.city());
            receivedEvents.add(toMap(event, "EventCreated", Map.of("eventId", event.eventId(), "name", event.name(), "city", event.city())));
        });
        eventBus.subscribe(TicketOrderReserved.class, event -> {
            log.info(">> Received TicketOrderReserved: id={}, orderId={}, quantity={}", event.id(), event.orderId(), event.quantity());
            receivedEvents.add(toMap(event, "TicketOrderReserved", Map.of("orderId", event.orderId(), "userId", event.userId(), "eventId", event.eventId(), "quantity", event.quantity(), "total", event.total(), "discount", event.discount())));
        });
        eventBus.subscribe(TicketOrderConfirmed.class, event -> {
            log.info(">> Received TicketOrderConfirmed: id={}, orderId={}", event.id(), event.orderId());
            receivedEvents.add(toMap(event, "TicketOrderConfirmed", Map.of("orderId", event.orderId(), "userId", event.userId(), "eventId", event.eventId(), "quantity", event.quantity(), "total", event.total())));
        });
        eventBus.subscribe(TicketOrderCancelled.class, event -> {
            log.info(">> Received TicketOrderCancelled: id={}, orderId={}", event.id(), event.orderId());
            receivedEvents.add(toMap(event, "TicketOrderCancelled", Map.of("orderId", event.orderId(), "userId", event.userId(), "eventId", event.eventId(), "quantity", event.quantity())));
        });
        eventBus.subscribe(FraudDetected.class, event -> {
            log.info(">> Received FraudDetected: id={}, userId={}, reason={}", event.id(), event.userId(), event.reason());
            receivedEvents.add(toMap(event, "FraudDetected", Map.of("userId", event.userId(), "ipAddress", event.ipAddress(), "reason", event.reason())));
        });
        log.info("Test subscriber registered for all domain event types");
    }

    @GetMapping("/received")
    public ResponseEntity<List<Map<String, Object>>> getReceivedEvents() {
        return ResponseEntity.ok(receivedEvents);
    }

    @DeleteMapping("/received")
    public ResponseEntity<Map<String, Object>> clearReceivedEvents() {
        int count = receivedEvents.size();
        receivedEvents.clear();
        return ResponseEntity.ok(Map.of("cleared", count));
    }

    private Map<String, Object> toMap(DomainEvent event, String type, Map<String, Object> payload) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("type", type);
        entry.put("id", event.id());
        entry.put("occurredAt", event.occurredAt());
        entry.putAll(payload);
        return entry;
    }

    @PostMapping("/event-created")
    public ResponseEntity<Map<String, Object>> publishEventCreated(@RequestBody EventCreatedRequest req) {
        var event = new EventCreated(
                UUID.randomUUID(), Instant.now(),
                req.eventId() != null ? req.eventId() : UUID.randomUUID(),
                req.name(),
                req.city()
        );
        eventBus.publish(event);
        log.info("Published EventCreated: id={}, name={}", event.id(), event.name());
        return ResponseEntity.ok(Map.of("published", "EventCreated", "eventId", event.id()));
    }

    @PostMapping("/ticket-order-reserved")
    public ResponseEntity<Map<String, Object>> publishTicketOrderReserved(@RequestBody TicketOrderReservedRequest req) {
        var event = new TicketOrderReserved(
                UUID.randomUUID(), Instant.now(),
                req.orderId() != null ? req.orderId() : UUID.randomUUID(),
                req.userId() != null ? req.userId() : UUID.randomUUID(),
                req.eventId() != null ? req.eventId() : UUID.randomUUID(),
                req.quantity(),
                req.total(),
                req.discount() != null ? req.discount() : BigDecimal.ZERO
        );
        eventBus.publish(event);
        log.info("Published TicketOrderReserved: id={}, orderId={}", event.id(), event.orderId());
        return ResponseEntity.ok(Map.of("published", "TicketOrderReserved", "eventId", event.id()));
    }

    @PostMapping("/ticket-order-confirmed")
    public ResponseEntity<Map<String, Object>> publishTicketOrderConfirmed(@RequestBody TicketOrderConfirmedRequest req) {
        var event = new TicketOrderConfirmed(
                UUID.randomUUID(), Instant.now(),
                req.orderId() != null ? req.orderId() : UUID.randomUUID(),
                req.userId() != null ? req.userId() : UUID.randomUUID(),
                req.eventId() != null ? req.eventId() : UUID.randomUUID(),
                req.quantity(),
                req.total()
        );
        eventBus.publish(event);
        log.info("Published TicketOrderConfirmed: id={}, orderId={}", event.id(), event.orderId());
        return ResponseEntity.ok(Map.of("published", "TicketOrderConfirmed", "eventId", event.id()));
    }

    @PostMapping("/ticket-order-cancelled")
    public ResponseEntity<Map<String, Object>> publishTicketOrderCancelled(@RequestBody TicketOrderCancelledRequest req) {
        var event = new TicketOrderCancelled(
                UUID.randomUUID(), Instant.now(),
                req.orderId() != null ? req.orderId() : UUID.randomUUID(),
                req.userId() != null ? req.userId() : UUID.randomUUID(),
                req.eventId() != null ? req.eventId() : UUID.randomUUID(),
                req.quantity()
        );
        eventBus.publish(event);
        log.info("Published TicketOrderCancelled: id={}, orderId={}", event.id(), event.orderId());
        return ResponseEntity.ok(Map.of("published", "TicketOrderCancelled", "eventId", event.id()));
    }

    @PostMapping("/fraud-detected")
    public ResponseEntity<Map<String, Object>> publishFraudDetected(@RequestBody FraudDetectedRequest req) {
        var event = new FraudDetected(
                UUID.randomUUID(), Instant.now(),
                req.userId() != null ? req.userId() : UUID.randomUUID(),
                req.ipAddress(),
                req.reason()
        );
        eventBus.publish(event);
        log.info("Published FraudDetected: id={}, userId={}", event.id(), event.userId());
        return ResponseEntity.ok(Map.of("published", "FraudDetected", "eventId", event.id()));
    }

    // --- Request DTOs ---

    record EventCreatedRequest(UUID eventId, String name, String city) {}
    record TicketOrderReservedRequest(UUID orderId, UUID userId, UUID eventId, int quantity, BigDecimal total, BigDecimal discount) {}
    record TicketOrderConfirmedRequest(UUID orderId, UUID userId, UUID eventId, int quantity, BigDecimal total) {}
    record TicketOrderCancelledRequest(UUID orderId, UUID userId, UUID eventId, int quantity) {}
    record FraudDetectedRequest(UUID userId, String ipAddress, String reason) {}
}
