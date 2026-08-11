package com.ticketwave.infrastructure.controller;

import com.ticketwave.application.ReserveTicketUseCase;
import com.ticketwave.application.TicketOrderService;
import com.ticketwave.infrastructure.dto.order.CreateOrderRequest;
import com.ticketwave.infrastructure.dto.order.OrderResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Ticket Orders", description = "Unified reservation + purchase flow (TicketOrder)")
public class TicketOrderController {

    private final TicketOrderService orderService;
    private final ReserveTicketUseCase reserveTicketUseCase;

    public TicketOrderController(TicketOrderService orderService, ReserveTicketUseCase reserveTicketUseCase) {
        this.orderService = orderService;
        this.reserveTicketUseCase = reserveTicketUseCase;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> reserve(@RequestBody CreateOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reserveTicketUseCase.reserve(request));
    }

    @GetMapping
    public ResponseEntity<List<OrderResponse>> listOrders() {
        return ResponseEntity.ok(orderService.listOrders());
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> get(@PathVariable UUID orderId) {
        return ResponseEntity.ok(orderService.getOrder(orderId));
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<Void> cancel(@PathVariable UUID orderId) {
        orderService.cancelOrder(orderId);
        return ResponseEntity.noContent().build();
    }
}