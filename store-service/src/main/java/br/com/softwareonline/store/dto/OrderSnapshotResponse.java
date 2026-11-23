package br.com.softwareonline.store.dto;

import br.com.softwareonline.store.domain.OrderItem;
import br.com.softwareonline.store.domain.PurchaseOrder;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resposta do endpoint INTERNO GET /internal/orders/{orderId}, consumido só pelo payment-service.
 * Os nomes dos campos precisam bater com payment-service/dto/OrderSnapshot.
 */
public record OrderSnapshotResponse(
        String orderId,
        String payerEmail,
        String status,
        List<Item> items
) {
    public record Item(
            String productId,
            String title,
            int quantity,
            BigDecimal unitPrice
    ) {
        static Item from(OrderItem item) {
            return new Item(
                    item.getProductId().toString(),
                    item.getTitle(),
                    item.getQuantity(),
                    item.getUnitPrice());
        }
    }

    public static OrderSnapshotResponse from(PurchaseOrder order) {
        return new OrderSnapshotResponse(
                order.getId().toString(),
                order.getPayerEmail(),
                order.getStatus().name(),
                order.getItems().stream().map(Item::from).toList());
    }
}
