package br.com.softwareonline.store.dto;

import br.com.softwareonline.store.domain.Product;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        String slug,
        String name,
        String description,
        BigDecimal price,
        String imageUrl,
        // false = sem chave de licença em estoque: o catálogo mostra "indisponível" (SPEC §8.4)
        boolean available
) {
    public static ProductResponse from(Product product, boolean inStock) {
        return new ProductResponse(
                product.getId(),
                product.getSlug(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getImageUrl(),
                inStock);
    }
}
