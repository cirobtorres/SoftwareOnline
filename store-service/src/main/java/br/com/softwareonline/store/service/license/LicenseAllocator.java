package br.com.softwareonline.store.service.license;

import br.com.softwareonline.store.domain.LicenseKey;
import br.com.softwareonline.store.domain.OrderItem;
import br.com.softwareonline.store.domain.PurchaseOrder;
import br.com.softwareonline.store.repository.LicenseKeyRepository;
import br.com.softwareonline.store.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * One key per purchased UNIT (SPEC §8.4), all or nothing per order.
 *
 * Idempotent: it only fills the units (order_item_id, unit_index) that have no key yet. A retried
 * webhook or a redelivered message finds every unit filled and allocates nothing; even if two
 * runs raced, uq_license_keys_order_item_unit stops the second one in the database.
 *
 * Concurrent, in two steps (always in this order: order row -> product rows by id -> keys):
 * 1. The product rows of the order are locked FOR UPDATE, sorted by id (no deadlock between
 *    orders with the same products). Allocations of the SAME product run one after the other,
 *    so "is there stock?" has an exact answer: without this, SKIP LOCKED made an order skip the
 *    keys another order was holding and go to AWAITING_STOCK while there was stock.
 * 2. SELECT ... FOR UPDATE SKIP LOCKED on the oldest AVAILABLE keys of the product. The only
 *    other writer of AVAILABLE rows is the revocation (a conditional UPDATE), which never
 *    makes two orders share a key.
 * Must run inside the caller's transaction, with the order row already locked.
 */
@Service
public class LicenseAllocator {
    private static final Logger log = LoggerFactory.getLogger(LicenseAllocator.class);

    /**
     * @param complete true if every unit of the order has a key now
     * @param keys     all the keys of the order (already allocated + allocated now); empty if not complete
     * @param missing  product title -> units without key (when not complete)
     */
    public record Allocation(boolean complete, List<LicenseKey> keys, Map<String, Integer> missing) {}

    private final LicenseKeyRepository keys;
    private final ProductRepository products;
    private final Clock clock;

    public LicenseAllocator(LicenseKeyRepository keys, ProductRepository products, Clock clock) {
        this.keys = keys;
        this.products = products;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Allocation allocate(PurchaseOrder order) {
        List<UUID> itemIds = order.getItems().stream().map(OrderItem::getId).toList();
        Map<UUID, List<LicenseKey>> existing = keys.findByOrderItemIdIn(itemIds).stream()
                .collect(Collectors.groupingBy(LicenseKey::getOrderItemId));

        // Only the products that still have units to fill (a fully allocated order locks nothing)
        Set<UUID> toLock = new TreeSet<>();
        for (OrderItem item : order.getItems()) {
            if (existing.getOrDefault(item.getId(), List.of()).size() < item.getQuantity()) {
                toLock.add(item.getProductId());
            }
        }
        toLock.forEach(products::lockForAllocation);

        Map<OrderItem, List<Integer>> missingUnits = new HashMap<>();
        Map<OrderItem, List<LicenseKey>> locked = new HashMap<>();
        Map<String, Integer> missing = new HashMap<>();

        for (OrderItem item : order.getItems()) {
            Set<Integer> filled = existing.getOrDefault(item.getId(), List.of()).stream()
                    .map(LicenseKey::getUnitIndex)
                    .collect(Collectors.toSet());
            List<Integer> units = IntStream.rangeClosed(1, item.getQuantity()).boxed().filter(u -> !filled.contains(u)).toList();
            if (units.isEmpty()) {
                continue;
            }
            List<LicenseKey> available = keys.lockAvailable(item.getProductId(), units.size());
            if (available.size() < units.size()) {
                missing.put(item.getTitle(), units.size() - available.size());
            }
            missingUnits.put(item, units);
            locked.put(item, available);
        }

        if (!missing.isEmpty()) {
            // Nothing is reserved: the locks end with the transaction and the keys stay AVAILABLE
            log.warn("Out of stock: order={} missing={}", order.getId(), missing);
            return new Allocation(false, List.of(), missing);
        }

        List<LicenseKey> all = new ArrayList<>();
        existing.values().forEach(all::addAll);
        var now = clock.instant();
        missingUnits.forEach((item, units) -> {
            List<LicenseKey> itemKeys = locked.get(item);
            for (int i = 0; i < units.size(); i++) {
                LicenseKey key = itemKeys.get(i);
                key.reserve(item.getId(), units.get(i), now);
                all.add(key);
            }
        });
        keys.flush(); // hit uq_license_keys_order_item_unit now, inside this transaction, if anything raced
        log.info("Keys reserved: order={} keys={}", order.getId(), all.size());
        return new Allocation(true, all, Map.of());
    }
}
