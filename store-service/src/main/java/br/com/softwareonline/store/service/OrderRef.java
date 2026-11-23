package br.com.softwareonline.store.service;

import br.com.softwareonline.store.domain.PurchaseOrder;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Resumo do pedido que sai da transação (a entidade não deve vazar para fora dela).
 *
 * @param created false quando o carrinho já tinha pedido e ele foi reaproveitado
 */
public record OrderRef(
        UUID id,
        UUID publicToken,
        BigDecimal total,
        boolean created
) {
    static OrderRef of(PurchaseOrder order, boolean created) {
        return new OrderRef(order.getId(), order.getPublicToken(), order.getTotal(), created);
    }
}
