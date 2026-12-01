package br.com.softwareonline.store.service.license;

import br.com.softwareonline.store.domain.LicenseKey;
import br.com.softwareonline.store.domain.LicenseKeyStatus;
import br.com.softwareonline.store.domain.Product;
import br.com.softwareonline.store.dto.admin.AdminLicenseKeyResponse;
import br.com.softwareonline.store.dto.admin.PageResponse;
import br.com.softwareonline.store.dto.admin.ProductStockResponse;
import br.com.softwareonline.store.exception.LicenseKeyNotFoundException;
import br.com.softwareonline.store.exception.LicenseKeyNotRevocableException;
import br.com.softwareonline.store.repository.LicenseKeyRepository;
import br.com.softwareonline.store.repository.ProductRepository;
import br.com.softwareonline.store.repository.ProductSpecifications;
import br.com.softwareonline.store.service.AdminProductService;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.*;

/** Keys in the admin panel (SPEC §8.4): masked listing, stock per product, revocation, delivery confirmation. */
@Service
public class AdminLicenseKeyService {
    private static final Logger log = LoggerFactory.getLogger(AdminLicenseKeyService.class);

    private final LicenseKeyRepository keys;
    private final ProductRepository products;
    private final EntityManager entityManager;
    private final Clock clock;

    public AdminLicenseKeyService(LicenseKeyRepository keys, ProductRepository products, EntityManager entityManager, Clock clock) {
        this.keys = keys;
        this.products = products;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    /** Newest first. {@code status} null = every status. */
    @Transactional(readOnly = true)
    public PageResponse<AdminLicenseKeyResponse> list(UUID productId, LicenseKeyStatus status, int page, int size) {
        Specification<LicenseKey> filter = (root, query, cb) -> {
            var predicate = cb.equal(root.get("productId"), productId);
            return status == null ? predicate : cb.and(predicate, cb.equal(root.get("status"), status));
        };
        Page<LicenseKey> result = keys.findAll(filter, PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), AdminProductService.MAX_PAGE_SIZE),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"))));

        Map<UUID, OrderRef> orders = ordersOf(result.getContent().stream()
                .map(LicenseKey::getOrderItemId).filter(java.util.Objects::nonNull).toList());
        return PageResponse.from(result, key -> {
            OrderRef order = key.getOrderItemId() == null ? null : orders.get(key.getOrderItemId());
            return AdminLicenseKeyResponse.from(key, order == null ? null : order.id(), order == null ? null : order.reference());
        });
    }

    /** Every product (not deleted), alphabetical, with the keys per status. */
    @Transactional(readOnly = true)
    public List<ProductStockResponse> stock() {
        Map<UUID, Map<LicenseKeyStatus, Long>> counts = new HashMap<>();
        for (Object[] row : keys.countByProductAndStatus()) {
            counts.computeIfAbsent((UUID) row[0], id -> new EnumMap<>(LicenseKeyStatus.class))
                    .put((LicenseKeyStatus) row[1], ((Number) row[2]).longValue());
        }
        List<Product> all = products.findAll(ProductSpecifications.adminSearch(null, null), Sort.by("name"));
        return all.stream().map(product -> {
            Map<LicenseKeyStatus, Long> byStatus = counts.getOrDefault(product.getId(), Map.of());
            return new ProductStockResponse(
                    product.getId(),
                    product.getName(),
                    product.isActive(),
                    byStatus.getOrDefault(LicenseKeyStatus.AVAILABLE, 0L),
                    byStatus.getOrDefault(LicenseKeyStatus.RESERVED, 0L),
                    byStatus.getOrDefault(LicenseKeyStatus.DELIVERED, 0L),
                    byStatus.getOrDefault(LicenseKeyStatus.REVOKED, 0L));
        }).toList();
    }

    /** AVAILABLE -> REVOKED. A key already allocated to an order cannot be revoked here. */
    @Transactional
    public AdminLicenseKeyResponse revoke(UUID id, UUID revokedBy) {
        LicenseKey key = keys.findById(id).orElseThrow(LicenseKeyNotFoundException::new);
        if (keys.revokeIfAvailable(id, clock.instant()) != 1) {
            LicenseKey current = keys.findById(id).orElseThrow(LicenseKeyNotFoundException::new);
            throw new LicenseKeyNotRevocableException(label(current.getStatus()));
        }
        log.info("License key revoked: key={} product={} by={}", id, key.getProductId(), revokedBy);
        LicenseKey revoked = keys.findById(id).orElseThrow(LicenseKeyNotFoundException::new);
        return AdminLicenseKeyResponse.from(revoked, null, null);
    }

    /** Callback of the notification-service after the e-mail went out: RESERVED -> DELIVERED. Idempotent. */
    @Transactional
    public int markDelivered(UUID orderId, Collection<UUID> licenseKeyIds) {
        int updated = keys.markDelivered(orderId, licenseKeyIds, clock.instant());
        log.info("License keys delivered: order={} updated={} of {}", orderId, updated, licenseKeyIds.size());
        return updated;
    }

    private record OrderRef(UUID id, String reference) {}

    private Map<UUID, OrderRef> ordersOf(List<UUID> orderItemIds) {
        Map<UUID, OrderRef> result = new HashMap<>();
        if (orderItemIds.isEmpty()) {
            return result;
        }
        List<Object[]> rows = entityManager.createQuery("""
                        select i.id, o.id, o.publicToken from OrderItem i join i.order o where i.id in :ids
                        """, Object[].class)
                .setParameter("ids", orderItemIds)
                .getResultList();
        for (Object[] row : rows) {
            String reference = row[2].toString().substring(0, 8).toUpperCase(Locale.ROOT);
            result.put((UUID) row[0], new OrderRef((UUID) row[1], reference));
        }
        return result;
    }

    private static String label(LicenseKeyStatus status) {
        return switch (status) {
            case AVAILABLE -> "disponível";
            case RESERVED -> "reservada para um pedido";
            case DELIVERED -> "entregue";
            case REVOKED -> "revogada";
        };
    }
}
