package com.ticketwave;

import com.ticketwave.domain.bus.EventBus;
import com.ticketwave.domain.events.EventCreated;
import com.ticketwave.domain.events.PromotionApplied;
import com.ticketwave.domain.events.TicketOrderConfirmed;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class EventBusPublishSubscribeTest {

    @Autowired
    private EventBus eventBus;

    @Test
    void publishedEvent_isDeliveredToSubscribedHandler() {
        List<EventCreated> received = new CopyOnWriteArrayList<>();
        eventBus.subscribe(EventCreated.class, received::add);

        EventCreated event = new EventCreated(UUID.randomUUID(), Instant.now(),
                UUID.randomUUID(), "Summer Festival", "Lima");

        eventBus.publish(event);

        assertEquals(List.of(event), received);
    }

    @Test
    void handler_onlyReceivesMatchingEventType() {
        List<PromotionApplied> received = new CopyOnWriteArrayList<>();
        eventBus.subscribe(PromotionApplied.class, received::add);

        eventBus.publish(new TicketOrderConfirmed(UUID.randomUUID(), Instant.now(),
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 2,
                new BigDecimal("200.00")));

        assertTrue(received.isEmpty());
    }

    @Test
    void everyHandlerForAnEventType_receivesTheEvent() {
        List<TicketOrderConfirmed> first = new CopyOnWriteArrayList<>();
        List<TicketOrderConfirmed> second = new CopyOnWriteArrayList<>();
        eventBus.subscribe(TicketOrderConfirmed.class, first::add);
        eventBus.subscribe(TicketOrderConfirmed.class, second::add);

        TicketOrderConfirmed event = new TicketOrderConfirmed(UUID.randomUUID(), Instant.now(),
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 1,
                new BigDecimal("50.00"));

        eventBus.publish(event);

        assertEquals(List.of(event), first);
        assertEquals(List.of(event), second);
    }
}
