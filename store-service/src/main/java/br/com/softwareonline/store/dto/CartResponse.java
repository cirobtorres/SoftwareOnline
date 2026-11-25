package br.com.softwareonline.store.dto;

import br.com.softwareonline.store.domain.Cart;
import br.com.softwareonline.store.domain.CartItem;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CartResponse(
        UUID id,
        String status,
        int itemCount,
        BigDecimal total,
        List<Item> items
) {
    public record Item(
            UUID productId,
            String slug,
            String name,
            String imageUrl,
            BigDecimal unitPrice,
            int quantity,
            BigDecimal subtotal,
            // false = produto excluído ou fora do catálogo depois de entrar no carrinho.
            // O checkout recusa o carrinho enquanto houver item indisponível
            boolean available
    ) {
        static Item from(CartItem item) {
            return new Item(
                    item.getProduct().getId(),
                    item.getProduct().getSlug(),
                    item.getProduct().getName(),
                    item.getProduct().getImageUrl(),
                    item.getProduct().getPrice(),
                    item.getQuantity(),
                    item.subtotal(),
                    item.getProduct().isAvailable());
        }
    }

    // Precisa ser chamado dentro da transação (os itens são carregados sob demanda)
    public static CartResponse from(Cart cart) {
        return new CartResponse(
                cart.getId(),
                cart.getStatus().name(),
                cart.itemCount(),
                cart.total(),
                cart.getItems().stream().map(Item::from).toList());
    }
}
