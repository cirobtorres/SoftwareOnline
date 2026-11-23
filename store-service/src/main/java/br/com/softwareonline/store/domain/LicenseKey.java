package br.com.softwareonline.store.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** One license key of a product. Available while orderItemId is null. */
@Entity
@Table(name = "license_keys")
public class LicenseKey {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "key_value", nullable = false, updatable = false, length = 500)
    private String keyValue;

    @Column(name = "order_item_id")
    private UUID orderItemId;

    @Column(name = "assigned_at")
    private Instant assignedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LicenseKey() {}

    public static LicenseKey create(UUID productId, String keyValue) {
        LicenseKey key = new LicenseKey();
        key.productId = productId;
        key.keyValue = keyValue;
        return key;
    }

    public void assignTo(UUID orderItemId) {
        this.orderItemId = orderItemId;
        this.assignedAt = Instant.now();
    }

    public boolean isAvailable() {
        return orderItemId == null;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public String getKeyValue() { return keyValue; }
    public UUID getOrderItemId() { return orderItemId; }
    public Instant getAssignedAt() { return assignedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
