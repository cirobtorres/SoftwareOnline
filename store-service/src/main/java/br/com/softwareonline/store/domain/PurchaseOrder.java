package br.com.softwareonline.store.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Pedido. O nome não é "Order" porque ORDER é palavra reservada em SQL/JPQL.
 *
 * Dois identificadores de propósito:
 * - id: interno. É o "orderId" que o payment-service e o Mercado Pago enxergam.
 * - publicToken: o que o cliente recebe para consultar o pedido (GET /api/orders/{publicToken}).
 */
@Entity
@Table(name = "orders")
public class PurchaseOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "public_token", nullable = false, updatable = false, unique = true)
    private UUID publicToken;

    // Um carrinho gera no máximo um pedido (é isso que torna o checkout repetível sem duplicar)
    @Column(name = "cart_id", updatable = false, unique = true)
    private UUID cartId;

    @Column(name = "payer_email", nullable = false, updatable = false, length = 254)
    private String payerEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    // Último status informado pelo payment-service (PENDING, IN_PROCESS, REJECTED...), só informativo
    @Column(name = "payment_status", length = 20)
    private String paymentStatus;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(name = "paid_at")
    private Instant paidAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("title ASC")
    private List<OrderItem> items = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PurchaseOrder() {}

    /** Congela o carrinho: copia nome e preço atuais de cada produto. */
    public static PurchaseOrder fromCart(Cart cart, String payerEmail) {
        PurchaseOrder order = new PurchaseOrder();
        order.publicToken = UUID.randomUUID();
        order.cartId = cart.getId();
        order.payerEmail = payerEmail;
        order.status = OrderStatus.PENDING_PAYMENT;
        for (CartItem cartItem : cart.getItems()) {
            order.items.add(OrderItem.snapshotOf(order, cartItem));
        }
        order.total = order.items.stream()
                .map(OrderItem::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        return order;
    }

    public void registerPaymentStatus(String status) {
        if (status != null && status.length() <= 20) {
            this.paymentStatus = status;
        }
    }

    /**
     * Pagamento confirmado (SPEC §8.4): PAID se toda unidade recebeu chave, AWAITING_STOCK se faltou estoque.
     * @return true se o pedido saiu de PENDING_PAYMENT agora (false = evento repetido)
     */
    public boolean confirmPayment(boolean licensesAllocated) {
        if (status != OrderStatus.PENDING_PAYMENT) {
            return false;
        }
        this.status = licensesAllocated ? OrderStatus.PAID : OrderStatus.AWAITING_STOCK;
        this.paidAt = Instant.now();
        return true;
    }

    /** Chegou estoque: AWAITING_STOCK -> PAID. @return false se o pedido não estava esperando */
    public boolean fulfillAwaitingStock() {
        if (status != OrderStatus.AWAITING_STOCK) {
            return false;
        }
        this.status = OrderStatus.PAID;
        return true;
    }

    public boolean isPaymentConfirmable() {
        return status == OrderStatus.PENDING_PAYMENT;
    }

    /** @return true se o pedido passou para REFUNDED */
    public boolean markRefunded() {
        if (status == OrderStatus.REFUNDED) {
            return false;
        }
        this.status = OrderStatus.REFUNDED;
        return true;
    }

    /** Confere se o valor que o Mercado Pago aprovou é exatamente o total do pedido. */
    public boolean totalMatches(BigDecimal amount) {
        return amount != null && total.compareTo(amount) == 0;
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
    public UUID getPublicToken() { return publicToken; }
    public UUID getCartId() { return cartId; }
    public String getPayerEmail() { return payerEmail; }
    public OrderStatus getStatus() { return status; }
    public String getPaymentStatus() { return paymentStatus; }
    public BigDecimal getTotal() { return total; }
    public Instant getPaidAt() { return paidAt; }
    public List<OrderItem> getItems() { return items; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
