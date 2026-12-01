package br.com.softwareonline.store.service;

import br.com.softwareonline.store.domain.Cart;
import br.com.softwareonline.store.domain.CartItem;
import br.com.softwareonline.store.domain.Product;
import br.com.softwareonline.store.dto.CartResponse;
import br.com.softwareonline.store.exception.CartNotFoundException;
import br.com.softwareonline.store.exception.OutOfStockException;
import br.com.softwareonline.store.exception.ProductNotFoundException;
import br.com.softwareonline.store.exception.ProductUnavailableException;
import br.com.softwareonline.store.repository.CartRepository;
import br.com.softwareonline.store.repository.ProductRepository;
import br.com.softwareonline.store.service.license.LicenseStock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CartService {
    private final CartRepository carts;
    private final ProductRepository products;
    private final LicenseStock stock;

    public CartService(CartRepository carts, ProductRepository products, LicenseStock stock) {
        this.carts = carts;
        this.products = products;
        this.stock = stock;
    }

    @Transactional
    public CartResponse create() {
        return response(carts.save(Cart.create()));
    }

    @Transactional(readOnly = true)
    public CartResponse get(UUID cartId) {
        Cart cart = carts.findWithItemsById(cartId)
                .orElseThrow(() -> new CartNotFoundException(cartId));
        return response(cart);
    }

    /** Without an AVAILABLE key the product cannot enter the cart (SPEC §8.4). */
    @Transactional
    public CartResponse addItem(UUID cartId, UUID productId, int quantity) {
        Cart cart = lock(cartId);

        Product product = products.findByIdAndDeletedAtIsNull(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId.toString()));
        if (!product.isAvailable()) {
            throw new ProductUnavailableException(product.getName());
        }
        if (stock.available(productId) == 0) {
            throw new OutOfStockException(product.getName());
        }

        cart.addItem(product, quantity);
        return response(cart);
    }

    @Transactional
    public CartResponse changeQuantity(UUID cartId, UUID productId, int quantity) {
        Cart cart = lock(cartId);
        // Item de produto excluído/indisponível só pode ser removido
        cart.getItems().stream()
                .filter(item -> productId.equals(item.getProduct().getId()))
                .findFirst()
                .filter(item -> !item.getProduct().isAvailable())
                .ifPresent(item -> {
                    throw new ProductUnavailableException(item.getProduct().getName());
                });
        cart.changeQuantity(productId, quantity);
        return response(cart);
    }

    @Transactional
    public CartResponse removeItem(UUID cartId, UUID productId) {
        Cart cart = lock(cartId);
        cart.removeItem(productId);
        return response(cart);
    }

    /** Items are flagged unavailable also when their product ran out of keys. */
    private CartResponse response(Cart cart) {
        return CartResponse.from(cart, stock.available(cart.getItems().stream().map(CartItem::getProduct).map(Product::getId).toList()));
    }

    private Cart lock(UUID cartId) {
        return carts.findByIdForUpdate(cartId)
                .orElseThrow(() -> new CartNotFoundException(cartId));
    }
}
