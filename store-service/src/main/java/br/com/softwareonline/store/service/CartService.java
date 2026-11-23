package br.com.softwareonline.store.service;

import br.com.softwareonline.store.domain.Cart;
import br.com.softwareonline.store.domain.Product;
import br.com.softwareonline.store.dto.CartResponse;
import br.com.softwareonline.store.exception.CartNotFoundException;
import br.com.softwareonline.store.exception.ProductNotFoundException;
import br.com.softwareonline.store.exception.ProductUnavailableException;
import br.com.softwareonline.store.repository.CartRepository;
import br.com.softwareonline.store.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CartService {
    private final CartRepository carts;
    private final ProductRepository products;

    public CartService(CartRepository carts, ProductRepository products) {
        this.carts = carts;
        this.products = products;
    }

    @Transactional
    public CartResponse create() {
        return CartResponse.from(carts.save(Cart.create()));
    }

    @Transactional(readOnly = true)
    public CartResponse get(UUID cartId) {
        Cart cart = carts.findWithItemsById(cartId)
                .orElseThrow(() -> new CartNotFoundException(cartId));
        return CartResponse.from(cart);
    }

    @Transactional
    public CartResponse addItem(UUID cartId, UUID productId, int quantity) {
        Cart cart = lock(cartId);

        Product product = products.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId.toString()));
        if (!product.isActive()) {
            throw new ProductUnavailableException(product.getName());
        }

        cart.addItem(product, quantity);
        return CartResponse.from(cart);
    }

    @Transactional
    public CartResponse changeQuantity(UUID cartId, UUID productId, int quantity) {
        Cart cart = lock(cartId);
        cart.changeQuantity(productId, quantity);
        return CartResponse.from(cart);
    }

    @Transactional
    public CartResponse removeItem(UUID cartId, UUID productId) {
        Cart cart = lock(cartId);
        cart.removeItem(productId);
        return CartResponse.from(cart);
    }

    private Cart lock(UUID cartId) {
        return carts.findByIdForUpdate(cartId)
                .orElseThrow(() -> new CartNotFoundException(cartId));
    }
}
