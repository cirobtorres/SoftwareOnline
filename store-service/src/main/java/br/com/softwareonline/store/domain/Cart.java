package br.com.softwareonline.store.domain;

import br.com.softwareonline.store.exception.CartItemNotFoundException;
import br.com.softwareonline.store.exception.CartNotActiveException;
import br.com.softwareonline.store.exception.InvalidQuantityException;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Carrinho de visitante (guest). O próprio id (UUID aleatório) funciona como "senha" do carrinho:
 * quem conhece o id acessa o carrinho. Por isso ele nunca deve aparecer em log nem em URL de terceiros.
 */
@Entity
@Table(name = "carts")
public class Cart {
    public static final int MAX_QUANTITY_PER_ITEM = 10;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CartStatus status;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<CartItem> items = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Cart() {}

    public static Cart create() {
        Cart cart = new Cart();
        cart.status = CartStatus.ACTIVE;
        return cart;
    }

    /** Adiciona o produto; se ele já estiver no carrinho, soma as quantidades. */
    public void addItem(Product product, int quantity) {
        requireActive();
        CartItem existing = findItem(product.getId());

        if (existing == null) {
            requireValidQuantity(quantity);
            items.add(CartItem.create(this, product, quantity));
        } else {
            int newQuantity = existing.getQuantity() + quantity;
            requireValidQuantity(newQuantity);
            existing.setQuantity(newQuantity);
        }
        touch();
    }

    /** Define a quantidade final (não soma). */
    public void changeQuantity(UUID productId, int quantity) {
        requireActive();
        requireValidQuantity(quantity);

        CartItem item = findItem(productId);
        if (item == null) {
            throw new CartItemNotFoundException(productId);
        }
        item.setQuantity(quantity);
        touch();
    }

    public void removeItem(UUID productId) {
        requireActive();
        boolean removed = items.removeIf(item -> productId.equals(item.getProduct().getId()));
        if (!removed) {
            throw new CartItemNotFoundException(productId);
        }
        touch();
    }

    public void markCheckedOut() {
        this.status = CartStatus.CHECKED_OUT;
        touch();
    }

    public BigDecimal total() {
        return items.stream()
                .map(CartItem::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public int itemCount() {
        return items.stream().mapToInt(CartItem::getQuantity).sum();
    }

    private CartItem findItem(UUID productId) {
        return items.stream()
                .filter(item -> productId.equals(item.getProduct().getId()))
                .findFirst()
                .orElse(null);
    }

    private void requireActive() {
        if (status != CartStatus.ACTIVE) {
            throw new CartNotActiveException(id);
        }
    }

    private void requireValidQuantity(int quantity) {
        if (quantity < 1 || quantity > MAX_QUANTITY_PER_ITEM) {
            throw new InvalidQuantityException(MAX_QUANTITY_PER_ITEM);
        }
    }

    // Mexer só na lista de itens não "suja" o carrinho; sem isto o updated_at não mudaria
    private void touch() {
        this.updatedAt = Instant.now();
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public CartStatus getStatus() { return status; }
    public List<CartItem> getItems() { return items; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
