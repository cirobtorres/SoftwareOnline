package br.com.softwareonline.store.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

/** Foto do item no momento da compra: nome e preço não mudam se o produto mudar depois. */
@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private PurchaseOrder order;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(nullable = false, updatable = false, length = 256)
    private String title;

    @Column(name = "unit_price", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false, updatable = false)
    private int quantity;

    protected OrderItem() {}

    static OrderItem snapshotOf(PurchaseOrder order, CartItem cartItem) {
        Product product = cartItem.getProduct();
        OrderItem item = new OrderItem();
        item.order = order;
        item.productId = product.getId();
        item.title = product.getName();
        item.unitPrice = product.getPrice();
        item.quantity = cartItem.getQuantity();
        return item;
    }

    public BigDecimal subtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public String getTitle() { return title; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
}
