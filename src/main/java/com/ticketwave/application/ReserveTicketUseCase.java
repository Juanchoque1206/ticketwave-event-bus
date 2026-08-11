package com.ticketwave.application;

import com.ticketwave.domain.bus.EventBus;
import com.ticketwave.domain.events.TicketOrderReserved;
import com.ticketwave.infrastructure.dto.order.CreateOrderRequest;
import com.ticketwave.infrastructure.dto.order.OrderResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class ReserveTicketUseCase {

    private final TicketOrderService orderService;
    private final EventBus eventBus;

    public ReserveTicketUseCase(TicketOrderService orderService, EventBus eventBus) {
        this.orderService = orderService;
        this.eventBus = eventBus;
    }

    @Transactional
    public OrderResponse reserve(CreateOrderRequest request) {
        OrderResponse response = orderService.createReservation(request);
        eventBus.publish(new TicketOrderReserved(
                UUID.randomUUID(),
                Instant.now(),
                response.id(),
                null,
                response.eventId(),
                response.quantity(),
                response.totalAmount(),
                response.discountAmount()));
        return response;
    }
}