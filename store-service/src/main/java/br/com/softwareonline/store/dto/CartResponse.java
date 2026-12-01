package br.com.softwareonline.store.dto;

import br.com.softwareonline.store.domain.Cart;
import br.com.softwareonline.store.domain.CartItem;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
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
            // false = produto excluído, fora do catálogo ou sem chave em estoque (SPEC §8.4).
            // O checkout recusa o carrinho enquanto houver item indisponível
            boolean available
    ) {
        static Item from(CartItem item, Map<UUID, Long> stock) {
            boolean inStock = stock == null || stock.getOrDefault(item.getProduct().getId(), 0L) > 0;
            return new Item(
                    item.getProduct().getId(),
                    item.getProduct().getSlug(),
                    item.getProduct().getName(),
                    item.getProduct().getImageUrl(),
                    item.getProduct().getPrice(),
                    item.getQuantity(),
                    item.subtotal(),
                    item.getProduct().isAvailable() && inStock);
        }
    }

    /** Sem informação de estoque (só exclusão/catálogo decidem). Dentro da transação. */
    public static CartResponse from(Cart cart) {
        return from(cart, null);
    }

    /** @param stock chaves AVAILABLE por produto (ausente = 0). Dentro da transação (itens carregados sob demanda) */
    public static CartResponse from(Cart cart, Map<UUID, Long> stock) {
        return new CartResponse(
                cart.getId(),
                cart.getStatus().name(),
                cart.itemCount(),
                cart.total(),
                cart.getItems().stream().map(item -> Item.from(item, stock)).toList());
    }
}
