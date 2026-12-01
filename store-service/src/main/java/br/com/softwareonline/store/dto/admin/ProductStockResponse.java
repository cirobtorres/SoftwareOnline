package br.com.softwareonline.store.dto.admin;

import java.util.UUID;

/** Keys of a product by status. {@code available} is what can still be sold. */
public record ProductStockResponse(
        UUID productId,
        String productName,
        boolean productActive,
        long available,
        long reserved,
        long delivered,
        long revoked
) {}
