package br.com.softwareonline.notification.event;

import java.math.BigDecimal;
import java.util.List;

/**
 * Event published by the store-service on RabbitMQ (exchange order.events).
 * Copy of the record over there: each service has its own, and the contract is the JSON (SPEC §8.4).
 *
 * v1 (no schemaVersion in the JSON = 0 here): no keys; the old flow fetched them from the store.
 * v2: for PAID, {@code licenses} has one ENCRYPTED key per purchased unit (AES-256-GCM).
 * Decrypted only when the e-mail is built (LicenseKeyDecryptor). toString hides the licenses.
 *
 * @param status AWAITING_STOCK | PAID | REFUNDED
 */
public record OrderStatusChangedEvent(
        int schemaVersion,
        String orderId,
        String publicToken,
        String status,
        String payerEmail,
        BigDecimal total,
        boolean licensesIssued,
        List<Item> items,
        List<License> licenses,
        String occurredAt
) {
    public static final int SUPPORTED_SCHEMA_VERSION = 2;

    public record Item(String orderItemId, String title, int quantity) {}

    public record License(
            String licenseKeyId,
            String orderItemId,
            String productId,
            String title,
            int unitIndex,
            String algorithm,
            String ciphertext,
            String nonce
    ) {
        @Override
        public String toString() {
            return "License[id=" + licenseKeyId + ", item=" + orderItemId + ", unit=" + unitIndex + "]";
        }
    }

    public List<Item> itemsOrEmpty() {
        return items == null ? List.of() : items;
    }

    public List<License> licensesOrEmpty() {
        return licenses == null ? List.of() : licenses;
    }

    @Override
    public String toString() {
        return "OrderStatusChangedEvent[v" + schemaVersion + ", order=" + orderId + ", status=" + status
                + ", licenses=" + licensesOrEmpty().size() + "]";
    }
}
