package br.com.softwareonline.store.domain;

/**
 * PENDING_PAYMENT -> PAID (payment confirmed and every unit got a key)
 * PENDING_PAYMENT -> AWAITING_STOCK (payment confirmed, no key in stock) -> PAID (after an import)
 * any -> REFUNDED
 */
public enum OrderStatus {
    PENDING_PAYMENT,
    AWAITING_STOCK,
    PAID,
    REFUNDED
}
