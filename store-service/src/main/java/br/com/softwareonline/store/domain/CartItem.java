package br.com.softwareonline.store.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cart_items")
public class CartItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false, updatable = false)
    private Cart cart;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CartItem() {}

    static CartItem create(Cart cart, Product product, int quantity) {
        CartItem item = new CartItem();
        item.cart = cart;
        item.product = product;
        item.quantity = quantity;
        return item;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    /** Subtotal com o preço ATUAL do produto (o carrinho nunca guarda preço). */
    public BigDecimal subtotal() {
        return product.getPrice().multiply(BigDecimal.valueOf(quantity));
    }

    void setQuantity(int quantity) { this.quantity = quantity; }

    public UUID getId() { return id; }
    public Product getProduct() { return product; }
    public int getQuantity() { return quantity; }
    public Instant getCreatedAt() { return createdAt; }
}
