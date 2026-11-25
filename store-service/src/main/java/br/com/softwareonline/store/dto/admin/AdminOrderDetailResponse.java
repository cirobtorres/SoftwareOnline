package br.com.softwareonline.store.dto.admin;

import br.com.softwareonline.store.domain.OrderItem;
import br.com.softwareonline.store.domain.PurchaseOrder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Detalhe da venda. Itens vêm do snapshot da compra (título e preço daquele momento).
 * O status do pagamento é o último que o payment-service informou ao store (evento), sem
 * consultar o payment-service. Não expõe cartId nem o publicToken completo (dá acesso público
 * ao pedido); as chaves de licença ficam para a Fase 4.
 */
public record AdminOrderDetailResponse(
        UUID id,
        String reference,
        String status,
        String paymentStatus,
        BigDecimal total,
        Instant createdAt,
        Instant paidAt,
        Instant updatedAt,
        Buyer buyer,
        List<Item> items
) {
    public record Buyer(String email) {}

    public record Item(
            UUID productId,
            String title,
            BigDecimal unitPrice,
            int quantity,
            BigDecimal subtotal
    ) {
        static Item from(OrderItem item) {
            return new Item(item.getProductId(), item.getTitle(), item.getUnitPrice(), item.getQuantity(), item.subtotal());
        }
    }

    public static AdminOrderDetailResponse from(PurchaseOrder order) {
        return new AdminOrderDetailResponse(
                order.getId(),
                referenceOf(order),
                order.getStatus().name(),
                order.getPaymentStatus(),
                order.getTotal(),
                order.getCreatedAt(),
                order.getPaidAt(),
                order.getUpdatedAt(),
                new Buyer(order.getPayerEmail()),
                order.getItems().stream().map(Item::from).toList());
    }

    static String referenceOf(PurchaseOrder order) {
        return order.getPublicToken().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }
}
