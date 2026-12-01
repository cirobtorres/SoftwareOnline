package br.com.softwareonline.store.event;

import br.com.softwareonline.store.domain.LicenseKey;
import br.com.softwareonline.store.domain.OrderItem;
import br.com.softwareonline.store.domain.PurchaseOrder;
import br.com.softwareonline.store.service.license.LicenseKeyCipher;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Published on RabbitMQ (exchange order.events) when an order becomes AWAITING_STOCK, PAID or REFUNDED.
 *
 * Contract version 2 (SPEC §8.4): for PAID it carries the keys ENCRYPTED (AES-256-GCM, AAD = licenseKeyId).
 * Only the notification-service decrypts them, when it builds the e-mail. Never plain text, never
 * logged (toString hides them).
 *
 * @param schemaVersion  2. A consumer seeing a higher version must not guess the fields
 * @param licensesIssued true only for PAID with every unit's key in {@code licenses} (kept from v1)
 * @param licenses       empty unless status = PAID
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
    public static final int SCHEMA_VERSION = 2;

    public record Item(String orderItemId, String title, int quantity) {}

    /** One key = one purchased unit. ciphertext/nonce in base64. */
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

    public static OrderStatusChangedEvent from(PurchaseOrder order) {
        return from(order, List.of());
    }

    public static OrderStatusChangedEvent from(PurchaseOrder order, List<LicenseKey> keys) {
        Map<UUID, OrderItem> itemsById = order.getItems().stream().collect(Collectors.toMap(OrderItem::getId, Function.identity()));
        List<Item> items = order.getItems().stream()
                .map(item -> new Item(item.getId().toString(), item.getTitle(), item.getQuantity()))
                .toList();

        Base64.Encoder base64 = Base64.getEncoder();
        List<License> licenses = keys.stream()
                .map(key -> {
                    OrderItem item = itemsById.get(key.getOrderItemId());
                    return new License(
                            key.getId().toString(),
                            key.getOrderItemId().toString(),
                            key.getProductId().toString(),
                            item == null ? "" : item.getTitle(),
                            key.getUnitIndex(),
                            LicenseKeyCipher.ALGORITHM,
                            base64.encodeToString(key.getKeyCiphertext()),
                            base64.encodeToString(key.getKeyNonce()));
                })
                .toList();

        boolean issued = "PAID".equals(order.getStatus().name()) && !licenses.isEmpty();
        return new OrderStatusChangedEvent(
                SCHEMA_VERSION,
                order.getId().toString(),
                order.getPublicToken().toString(),
                order.getStatus().name(),
                order.getPayerEmail(),
                order.getTotal(),
                issued,
                items,
                licenses,
                Instant.now().toString());
    }

    @Override
    public String toString() {
        return "OrderStatusChangedEvent[v" + schemaVersion + ", order=" + orderId + ", status=" + status
                + ", licenses=" + licenses.size() + "]";
    }
}
