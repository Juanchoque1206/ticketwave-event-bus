package com.ticketwave.infrastructure.notification;

import com.ticketwave.application.NotificationService;
import com.ticketwave.domain.bus.EventBus;
import com.ticketwave.domain.events.TicketOrderCancelled;
import com.ticketwave.domain.events.TicketOrderConfirmed;
import com.ticketwave.domain.events.TicketOrderReserved;
import com.ticketwave.domain.events.TicketRefunded;
import com.ticketwave.domain.notification.NotificationType;
import com.ticketwave.domain.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Subscriber adapter that turns order lifecycle domain events into user
 * notifications, keeping the notification channel decoupled from the
 * application services that trigger it.
 */
@Component
public class NotificationEventSubscriber {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventSubscriber.class);

    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public NotificationEventSubscriber(EventBus eventBus,
                                       UserRepository userRepository,
                                       NotificationService notificationService) {
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        eventBus.subscribe(TicketOrderReserved.class, this::onReserved);
        eventBus.subscribe(TicketOrderConfirmed.class, this::onConfirmed);
        eventBus.subscribe(TicketOrderCancelled.class, this::onCancelled);
        eventBus.subscribe(TicketRefunded.class, this::onRefunded);
    }

    private void onReserved(TicketOrderReserved event) {
        notify(event.userId(), NotificationType.ORDER_CONFIRMATION,
                "Reservation created",
                "Your reservation " + event.orderId() + " is pending confirmation.");
    }

    private void onConfirmed(TicketOrderConfirmed event) {
        notify(event.userId(), NotificationType.PAYMENT_RECEIVED,
                "Payment received",
                "Payment for order " + event.orderId() + " was received.");
    }

    private void onCancelled(TicketOrderCancelled event) {
        notify(event.userId(), NotificationType.ORDER_CANCELLED,
                "Order cancelled",
                "Your order " + event.orderId() + " has been cancelled.");
    }

    private void onRefunded(TicketRefunded event) {
        notify(event.userId(), NotificationType.ORDER_CANCELLED,
                "Refund processed",
                "Refund of " + event.amount() + " for ticket " + event.ticketId() + " was processed.");
    }

    private void notify(java.util.UUID userId, NotificationType type, String subject, String body) {
        if (userId == null) {
            log.warn("Notification skipped, no user associated");
            return;
        }
        userRepository.findById(userId).ifPresentOrElse(
                user -> notificationService.send(user, type, subject, body),
                () -> log.warn("Notification skipped, user {} not found", userId));
    }
}