package br.com.softwareonline.store.dto.admin;

import br.com.softwareonline.store.domain.LicenseKey;

import java.time.Instant;
import java.util.UUID;

/** A key in the admin listing: MASKED (last 4 characters). The full key never goes back to the browser. */
public record AdminLicenseKeyResponse(
        UUID id,
        UUID productId,
        String maskedKey,
        String status,
        UUID orderId,
        String orderReference,
        Instant createdAt,
        Instant reservedAt,
        Instant deliveredAt,
        Instant revokedAt
) {
    public static String mask(String last4) {
        return "••••" + (last4 == null ? "" : last4);
    }

    public static AdminLicenseKeyResponse from(LicenseKey key, UUID orderId, String orderReference) {
        return new AdminLicenseKeyResponse(
                key.getId(),
                key.getProductId(),
                mask(key.getKeyLast4()),
                key.getStatus().name(),
                orderId,
                orderReference,
                key.getCreatedAt(),
                key.getReservedAt(),
                key.getDeliveredAt(),
                key.getRevokedAt());
    }
}
