package br.com.softwareonline.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "order_id", nullable = false, updatable = false, length = 64, unique = true)
    private String orderId;

    @Column(name = "preference_id", nullable = false, length = 100)
    private String preferenceId;

    @Column(name = "mp_payment_id")
    private Long mpPaymentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(name = "status_detail", length = 100)
    private String statusDetail;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "payer_email", nullable = false, length = 254)
    private String payerEmail;

    @Column(name = "init_point", nullable = false, length = 500)
    private String initPoint;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Payment() {}

    public static Payment create(
            String orderId,
            String preferenceId,
            String initPoint,
            BigDecimal amount,
            String currency,
            String payerEmail
    ) {
        Payment payment = new Payment();
        payment.orderId = orderId;
        payment.preferenceId = preferenceId;
        payment.initPoint = initPoint;
        payment.amount = amount;
        payment.currency = currency;
        payment.payerEmail = payerEmail;
        payment.status = PaymentStatus.PENDING;
        return payment;
    }

    /**
     * Aplica o estado de um pagamento do Mercado Pago a este pedido.
     *
     * @return true se o status mudou (só nesse caso vale publicar evento)
     */
    public boolean applyMercadoPagoPayment(
            Long mercadoPagoPaymentId,
            PaymentStatus newStatus,
            String newStatusDetail
    ) {
        boolean otherAttempt = mpPaymentId != null && !mpPaymentId.equals(mercadoPagoPaymentId);

        // Cliente pode tentar pagar várias vezes. Um webhook atrasado de uma tentativa
        // pior (ex.: recusada) não pode sobrescrever uma tentativa melhor (ex.: aprovada)
        if (otherAttempt && newStatus.priority() <= status.priority()) {
            return false;
        }

        boolean statusChanged = status != newStatus;
        this.mpPaymentId = mercadoPagoPaymentId;
        this.status = newStatus;
        this.statusDetail = newStatusDetail;
        return statusChanged;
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
    public String getOrderId() { return orderId; }
    public String getPreferenceId() { return preferenceId; }
    public Long getMpPaymentId() { return mpPaymentId; }
    public PaymentStatus getStatus() { return status; }
    public String getStatusDetail() { return statusDetail; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getPayerEmail() { return payerEmail; }
    public String getInitPoint() { return initPoint; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
