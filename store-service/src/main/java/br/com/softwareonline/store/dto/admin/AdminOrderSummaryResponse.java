package br.com.softwareonline.store.dto.admin;

import br.com.softwareonline.store.domain.PurchaseOrder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Linha da listagem de vendas (sem itens: evita carregar a coleção de cada pedido). */
public record AdminOrderSummaryResponse(
        UUID id,
        // Mesmo código curto do e-mail ao cliente (8 primeiros caracteres do publicToken)
        String reference,
        String status,
        String paymentStatus,
        BigDecimal total,
        String payerEmail,
        Instant createdAt,
        Instant paidAt
) {
    public static AdminOrderSummaryResponse from(PurchaseOrder order) {
        return new AdminOrderSummaryResponse(
                order.getId(),
                AdminOrderDetailResponse.referenceOf(order),
                order.getStatus().name(),
                order.getPaymentStatus(),
                order.getTotal(),
                order.getPayerEmail(),
                order.getCreatedAt(),
                order.getPaidAt());
    }
}
