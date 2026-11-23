package br.com.softwareonline.notification.event;

import java.math.BigDecimal;
import java.util.List;

/**
 * Event published by the store-service on RabbitMQ (exchange order.events).
 * Copy of the record over there: each service has its own, and the contract is the JSON.
 * It never carries license keys; they are fetched from the store (see StoreClient).
 */
public record OrderStatusChangedEvent(
        String orderId,
        String publicToken,
        String status,
        String payerEmail,
        BigDecimal total,
        boolean licensesIssued,
        List<Item> items,
        String occurredAt
) {
    public record Item(String title, int quantity) {}
}
