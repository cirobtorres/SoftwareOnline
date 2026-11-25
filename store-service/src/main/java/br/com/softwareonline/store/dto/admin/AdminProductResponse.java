package br.com.softwareonline.store.dto.admin;

import br.com.softwareonline.store.domain.Product;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AdminProductResponse(
        UUID id,
        String slug,
        String name,
        String description,
        BigDecimal price,
        String imageUrl,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
    public static AdminProductResponse from(Product product) {
        return new AdminProductResponse(
                product.getId(),
                product.getSlug(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getImageUrl(),
                product.isActive(),
                product.getCreatedAt(),
                product.getUpdatedAt());
    }
}
