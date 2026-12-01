package br.com.softwareonline.store.domain;

import jakarta.persistence.*;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

/**
 * One license key (SPEC §8.4). The key itself is a secret: only its AES-256-GCM ciphertext,
 * its HMAC fingerprint and its last 4 characters are stored. The id is chosen BEFORE persisting
 * because it is the AAD of the encryption.
 */
@Entity
@Table(name = "license_keys", uniqueConstraints = {
        @UniqueConstraint(name = "uq_license_keys_product_fingerprint", columnNames = {"product_id", "key_fingerprint"}),
        @UniqueConstraint(name = "uq_license_keys_order_item_unit", columnNames = {"order_item_id", "unit_index"}),
        @UniqueConstraint(name = "uq_license_keys_nonce", columnNames = {"key_nonce"})
})
public class LicenseKey implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "key_ciphertext", nullable = false, updatable = false)
    private byte[] keyCiphertext;

    @Column(name = "key_nonce", nullable = false, updatable = false, length = 12)
    private byte[] keyNonce;

    @Column(name = "key_fingerprint", nullable = false, updatable = false, length = 64)
    private String keyFingerprint;

    @Column(name = "key_last4", nullable = false, updatable = false, length = 4)
    private String keyLast4;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LicenseKeyStatus status;

    @Column(name = "order_item_id")
    private UUID orderItemId;

    @Column(name = "unit_index")
    private Short unitIndex;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(name = "reserved_at")
    private Instant reservedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Transient
    private boolean isNew;

    protected LicenseKey() {}

    /** New stock. {@code id} must be the one used as AAD in the encryption. */
    public static LicenseKey available(
            UUID id, UUID productId, byte[] ciphertext, byte[] nonce, String fingerprint, String last4, UUID createdBy, Instant now) {
        LicenseKey key = new LicenseKey();
        key.id = id;
        key.productId = productId;
        key.keyCiphertext = ciphertext;
        key.keyNonce = nonce;
        key.keyFingerprint = fingerprint;
        key.keyLast4 = last4;
        key.status = LicenseKeyStatus.AVAILABLE;
        key.createdBy = createdBy;
        key.createdAt = now;
        key.isNew = true;
        return key;
    }

    /** Allocation to one purchased unit (payment confirmed). */
    public void reserve(UUID orderItemId, int unitIndex, Instant now) {
        if (status != LicenseKeyStatus.AVAILABLE) {
            throw new IllegalStateException("Chave " + id + " não está disponível (" + status + ")");
        }
        this.status = LicenseKeyStatus.RESERVED;
        this.orderItemId = orderItemId;
        this.unitIndex = (short) unitIndex;
        this.reservedAt = now;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @Override
    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public byte[] getKeyCiphertext() { return keyCiphertext; }
    public byte[] getKeyNonce() { return keyNonce; }
    public String getKeyFingerprint() { return keyFingerprint; }
    public String getKeyLast4() { return keyLast4; }
    public LicenseKeyStatus getStatus() { return status; }
    public UUID getOrderItemId() { return orderItemId; }
    public Integer getUnitIndex() { return unitIndex == null ? null : unitIndex.intValue(); }
    public Instant getCreatedAt() { return createdAt; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getReservedAt() { return reservedAt; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public Instant getRevokedAt() { return revokedAt; }

    @Override
    public String toString() {
        return "LicenseKey[id=" + id + ", product=" + productId + ", status=" + status + "]";
    }
}
