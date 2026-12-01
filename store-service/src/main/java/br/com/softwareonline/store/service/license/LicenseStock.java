package br.com.softwareonline.store.service.license;

import br.com.softwareonline.store.repository.LicenseKeyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * AVAILABLE keys per product (SPEC §8.4): without stock a product cannot be bought (cart,
 * checkout) and shows "indisponível" in the public catalog. RESERVED keys are not stock.
 */
@Service
public class LicenseStock {
    private final LicenseKeyRepository keys;

    public LicenseStock(LicenseKeyRepository keys) {
        this.keys = keys;
    }

    /** Products without any AVAILABLE key are missing from the map (= 0). */
    @Transactional(readOnly = true)
    public Map<UUID, Long> available(Collection<UUID> productIds) {
        Map<UUID, Long> stock = new HashMap<>();
        if (productIds.isEmpty()) {
            return stock;
        }
        for (Object[] row : keys.countAvailable(productIds)) {
            stock.put((UUID) row[0], ((Number) row[1]).longValue());
        }
        return stock;
    }

    public long available(UUID productId) {
        return available(java.util.List.of(productId)).getOrDefault(productId, 0L);
    }
}
