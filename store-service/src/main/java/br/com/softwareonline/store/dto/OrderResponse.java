package br.com.softwareonline.store.dto;

import br.com.softwareonline.store.domain.OrderItem;
import br.com.softwareonline.store.domain.PurchaseOrder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Visão pública do pedido. Sem id interno e sem e-mail de propósito. */
public record OrderResponse(
        UUID publicToken,
        String status,
        String paymentStatus,
        BigDecimal total,
        Instant createdAt,
        Instant paidAt,
        List<Item> items
) {
    public record Item(
            UUID productId,
            String title,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal subtotal
    ) {
        static Item from(OrderItem item) {
            return new Item(
                    item.getProductId(),
                    item.getTitle(),
                    item.getQuantity(),
                    item.getUnitPrice(),
                    item.subtotal());
        }
    }

    public static OrderResponse from(PurchaseOrder order) {
        return new OrderResponse(
                order.getPublicToken(),
                order.getStatus().name(),
                order.getPaymentStatus(),
                order.getTotal(),
                order.getCreatedAt(),
                order.getPaidAt(),
                order.getItems().stream().map(Item::from).toList());
    }
}
