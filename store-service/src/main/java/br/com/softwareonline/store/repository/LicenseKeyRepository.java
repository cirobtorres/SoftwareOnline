package br.com.softwareonline.store.repository;

import br.com.softwareonline.store.domain.LicenseKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface LicenseKeyRepository extends JpaRepository<LicenseKey, UUID> {

    // SKIP LOCKED: two orders paid at the same time never fight for (or receive) the same key
    @Query(value = """
            SELECT * FROM license_keys
            WHERE product_id = :productId AND order_item_id IS NULL
            ORDER BY created_at
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<LicenseKey> lockAvailable(@Param("productId") UUID productId, @Param("limit") int limit);

    List<LicenseKey> findByOrderItemIdIn(Collection<UUID> orderItemIds);
}
