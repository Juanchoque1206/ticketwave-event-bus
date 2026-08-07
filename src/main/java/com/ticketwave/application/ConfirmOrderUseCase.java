package com.ticketwave.application;

import com.ticketwave.domain.bus.EventBus;
import com.ticketwave.domain.events.TicketOrderConfirmed;
import com.ticketwave.domain.order.TicketOrder;
import com.ticketwave.domain.order.TicketOrderRepository;
import com.ticketwave.infrastructure.dto.payment.CreatePaymentRequest;
import com.ticketwave.infrastructure.dto.payment.PaymentResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class ConfirmOrderUseCase {

    private final PaymentService paymentService;
    private final TicketOrderRepository orderRepository;
    private final EventBus eventBus;

    public ConfirmOrderUseCase(PaymentService paymentService,
                               TicketOrderRepository orderRepository,
                               EventBus eventBus) {
        this.paymentService = paymentService;
        this.orderRepository = orderRepository;
        this.eventBus = eventBus;
    }

    @Transactional
    public PaymentResponse confirm(CreatePaymentRequest request) {
        PaymentResponse payment = paymentService.create(request);
        orderRepository.findById(request.orderId()).ifPresent(order -> publishConfirmed(order, payment));
        return payment;
    }

    private void publishConfirmed(TicketOrder order, PaymentResponse payment) {
        eventBus.publish(new TicketOrderConfirmed(
                UUID.randomUUID(),
                Instant.now(),
                order.getId(),
                order.getUser().getId(),
                order.getEvent().getId(),
                order.getQuantity(),
                payment.amount()));
    }
}