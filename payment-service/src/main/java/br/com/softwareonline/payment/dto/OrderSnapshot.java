package br.com.softwareonline.payment.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Pedido como o store-service o enxerga (resposta de GET /internal/orders/{orderId}). */
public record OrderSnapshot(
        String orderId,
        String payerEmail,
        String status,
        List<OrderItem> items
) {
    public static final String PENDING_PAYMENT = "PENDING_PAYMENT";

    public record OrderItem(
            String productId,
            String title,
            int quantity,
            BigDecimal unitPrice
    ) {}

    public boolean canBePaid() {
        return PENDING_PAYMENT.equals(status) && items != null && !items.isEmpty();
    }

    /** Valor a cobrar, calculado aqui a partir dos itens que o store informou. */
    public BigDecimal total() {
        return items.stream()
                .map(item -> item.unitPrice().multiply(BigDecimal.valueOf(item.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
