package br.com.softwareonline.store.event;

import br.com.softwareonline.store.domain.OrderItem;
import br.com.softwareonline.store.domain.PurchaseOrder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Published on RabbitMQ (exchange order.events) when an order becomes PAID or REFUNDED.
 * Never carries license keys: the notification-service fetches them from the store (internal API).
 *
 * @param licensesIssued for PAID: true when every unit got a key; false means "paid, but out of stock"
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

    public static OrderStatusChangedEvent from(PurchaseOrder order, boolean licensesIssued) {
        List<Item> items = order.getItems().stream()
                .map((OrderItem item) -> new Item(item.getTitle(), item.getQuantity()))
                .toList();

        return new OrderStatusChangedEvent(
                order.getId().toString(),
                order.getPublicToken().toString(),
                order.getStatus().name(),
                order.getPayerEmail(),
                order.getTotal(),
                licensesIssued,
                items,
                Instant.now().toString());
    }
}
