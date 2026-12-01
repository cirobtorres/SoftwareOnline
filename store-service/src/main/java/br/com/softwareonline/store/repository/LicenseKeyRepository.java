package br.com.softwareonline.store.repository;

import br.com.softwareonline.store.domain.LicenseKey;
import br.com.softwareonline.store.domain.LicenseKeyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface LicenseKeyRepository extends JpaRepository<LicenseKey, UUID>, JpaSpecificationExecutor<LicenseKey> {

    /**
     * Oldest AVAILABLE keys of the product, locked. SKIP LOCKED: two orders paid at the same
     * time never fight for (or receive) the same key; the second one takes the next ones.
     */
    @Query(value = """
            SELECT * FROM license_keys
            WHERE product_id = :productId AND status = 'AVAILABLE'
            ORDER BY created_at, id
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<LicenseKey> lockAvailable(@Param("productId") UUID productId, @Param("limit") int limit);

    List<LicenseKey> findByOrderItemIdIn(Collection<UUID> orderItemIds);

    /** Rows: [productId, count]. */
    @Query("""
            select k.productId, count(k) from LicenseKey k
            where k.status = br.com.softwareonline.store.domain.LicenseKeyStatus.AVAILABLE and k.productId in :productIds
            group by k.productId
            """)
    List<Object[]> countAvailable(@Param("productIds") Collection<UUID> productIds);

    /** Rows: [productId, status, count], for the admin stock table. */
    @Query("select k.productId, k.status, count(k) from LicenseKey k group by k.productId, k.status")
    List<Object[]> countByProductAndStatus();

    /** Which of these fingerprints the product already has (any status: a revoked key is still a duplicate). */
    @Query("select k.keyFingerprint from LicenseKey k where k.productId = :productId and k.keyFingerprint in :fingerprints")
    List<String> findExistingFingerprints(@Param("productId") UUID productId, @Param("fingerprints") Collection<String> fingerprints);

    /** AVAILABLE -> REVOKED, atomic. @return 1 if revoked now, 0 if it was not AVAILABLE */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update LicenseKey k set k.status = br.com.softwareonline.store.domain.LicenseKeyStatus.REVOKED, k.revokedAt = :now
            where k.id = :id and k.status = br.com.softwareonline.store.domain.LicenseKeyStatus.AVAILABLE
            """)
    int revokeIfAvailable(@Param("id") UUID id, @Param("now") Instant now);

    /**
     * RESERVED -> DELIVERED after the e-mail was sent. Only keys of THIS order; already delivered
     * ones are left as they are (the callback may be retried).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update LicenseKey k set k.status = br.com.softwareonline.store.domain.LicenseKeyStatus.DELIVERED, k.deliveredAt = :now
            where k.id in :ids and k.status = br.com.softwareonline.store.domain.LicenseKeyStatus.RESERVED
              and k.orderItemId in (select i.id from OrderItem i where i.order.id = :orderId)
            """)
    int markDelivered(@Param("orderId") UUID orderId, @Param("ids") Collection<UUID> ids, @Param("now") Instant now);

    long countByStatus(LicenseKeyStatus status);
}
