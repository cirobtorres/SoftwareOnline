package br.com.softwareonline.store.service;

import br.com.softwareonline.store.TestFixtures;
import br.com.softwareonline.store.domain.Cart;
import br.com.softwareonline.store.domain.Product;
import br.com.softwareonline.store.dto.CartResponse;
import br.com.softwareonline.store.exception.ProductNotFoundException;
import br.com.softwareonline.store.exception.ProductUnavailableException;
import br.com.softwareonline.store.repository.CartRepository;
import br.com.softwareonline.store.repository.ProductRepository;
import br.com.softwareonline.store.repository.PurchaseOrderRepository;
import br.com.softwareonline.store.service.license.LicenseAllocator;
import br.com.softwareonline.store.service.license.LicenseStock;
import br.com.softwareonline.store.service.license.StockAlertNotifier;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A product deleted after entering a cart: shown as unavailable, blocks the checkout. */
@ExtendWith(MockitoExtension.class)
class DeletedProductInCartTest {

    @Mock CartRepository carts;
    @Mock ProductRepository products;
    @Mock PurchaseOrderRepository orders;
    @Mock LicenseAllocator allocator;
    @Mock LicenseStock stock;
    @Mock StockAlertNotifier stockAlerts;
    @Mock ApplicationEventPublisher events;

    Product kept;
    Product deleted;
    Cart cart;
    UUID cartId;

    @BeforeEach
    void setUp() {
        kept = TestFixtures.product("coreldraw", "199.90");
        deleted = TestFixtures.product("autocad", "299.90");

        cart = Cart.create();
        cartId = UUID.randomUUID();
        ReflectionTestUtils.setField(cart, "id", cartId);
        cart.addItem(kept, 1);
        cart.addItem(deleted, 2);

        deleted.softDelete();
    }

    @Test
    void cartFlagsTheDeletedItemAsUnavailable() {
        CartResponse response = CartResponse.from(cart);

        assertThat(response.items())
                .extracting(CartResponse.Item::slug, CartResponse.Item::available)
                .containsExactlyInAnyOrder(
                        Tuple.tuple("coreldraw", true),
                        Tuple.tuple("autocad", false));
    }

    @Test
    void checkoutIsBlocked() {
        OrderService orderService = new OrderService(carts, orders, allocator, stock, stockAlerts, events);
        when(carts.findByIdForUpdate(cartId)).thenReturn(Optional.of(cart));
        when(orders.findByCartId(cartId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.getOrCreateFromCart(cartId, "cliente@exemplo.com"))
                .isInstanceOf(ProductUnavailableException.class);
        verify(orders, never()).save(any());
    }

    @Test
    void deletedItemCanOnlyBeRemoved() {
        CartService cartService = new CartService(carts, products, stock);
        when(carts.findByIdForUpdate(cartId)).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> cartService.changeQuantity(cartId, deleted.getId(), 1))
                .isInstanceOf(ProductUnavailableException.class);

        CartResponse afterRemove = cartService.removeItem(cartId, deleted.getId());
        assertThat(afterRemove.items()).extracting(CartResponse.Item::slug).containsExactly("coreldraw");
    }

    @Test
    void deletedProductCannotBeAdded() {
        CartService cartService = new CartService(carts, products, stock);
        when(carts.findByIdForUpdate(cartId)).thenReturn(Optional.of(cart));
        when(products.findByIdAndDeletedAtIsNull(deleted.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addItem(cartId, deleted.getId(), 1))
                .isInstanceOf(ProductNotFoundException.class);
    }
}
