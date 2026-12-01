package br.com.softwareonline.store.service.license;

import br.com.softwareonline.store.domain.LicenseKey;
import br.com.softwareonline.store.domain.LicenseKeyStatus;
import br.com.softwareonline.store.domain.Product;
import br.com.softwareonline.store.domain.PurchaseOrder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Several orders paid at the same moment, each one in its own REAL transaction (the test does
 * not wrap them): FOR UPDATE SKIP LOCKED must never give the same key to two orders.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class LicenseConcurrencyDataJpaTest extends LicenseDataJpaTestBase {

    @Autowired PlatformTransactionManager transactionManager;

    /**
     * These tests COMMIT (no test transaction to roll back), and the H2 database is shared with the
     * other license tests: delete everything, children first, with plain SQL (no cascade surprises).
     */
    @AfterEach
    void cleanUp() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            for (String table : List.of("license_keys", "order_items", "orders", "cart_items", "carts", "products")) {
                em.createNativeQuery("DELETE FROM " + table).executeUpdate();
            }
        });
    }

    private <T> T inTransaction(Callable<T> work) {
        return new TransactionTemplate(transactionManager).execute(status -> {
            try {
                return work.call();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /** Runs the allocation of every order at once; returns how many were complete. */
    private int allocateConcurrently(List<UUID> orderIds) throws Exception {
        LicenseAllocator allocator = new LicenseAllocator(keys, products, clock);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(orderIds.size());
        try {
            List<Future<Boolean>> results = new ArrayList<>();
            for (UUID orderId : orderIds) {
                results.add(pool.submit(() -> {
                    start.await();
                    return inTransaction(() -> {
                        PurchaseOrder order = orders.findByIdForUpdate(orderId).orElseThrow();
                        order.getItems().size();
                        return allocator.allocate(order).complete();
                    });
                }));
            }
            start.countDown();
            int complete = 0;
            for (Future<Boolean> result : results) {
                if (result.get(30, TimeUnit.SECONDS)) complete++;
            }
            return complete;
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void enoughStockForEveryoneGivesEachUnitADifferentKey() throws Exception {
        Product product = inTransaction(() -> product("autocad"));
        for (int i = 1; i <= 8; i++) {
            String key = "KEY-CONC-%04d".formatted(i);
            inTransaction(() -> stock(product, key));
        }
        List<UUID> orderIds = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            orderIds.add(inTransaction(() -> order(product, 2)).getId());
        }

        // Allocation is serialized per product: with stock for everyone, nobody goes to AWAITING_STOCK
        assertThat(allocateConcurrently(orderIds)).isEqualTo(4);

        List<LicenseKey> all = inTransaction(() -> keysOf(product));
        assertThat(all).hasSize(8).allMatch(key -> key.getStatus() == LicenseKeyStatus.RESERVED);
        // 8 keys, 8 different (item, unit) pairs: nobody got the same key, nobody got two for one unit
        assertThat(all).extracting(key -> key.getOrderItemId() + "/" + key.getUnitIndex()).doesNotHaveDuplicates().hasSize(8);
    }

    @Test
    void shortStockServesExactlyAsManyOrdersAsThereAreKeys() throws Exception {
        Product product = inTransaction(() -> product("coreldraw"));
        for (int i = 1; i <= 5; i++) {
            String key = "KEY-SHORT-%04d".formatted(i);
            inTransaction(() -> stock(product, key));
        }
        List<UUID> orderIds = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            orderIds.add(inTransaction(() -> order(product, 1)).getId());
        }

        // Exactly as many orders as keys are served; the other 3 get nothing (all or nothing)
        assertThat(allocateConcurrently(orderIds)).isEqualTo(5);

        List<LicenseKey> all = inTransaction(() -> keysOf(product));
        assertThat(all).allMatch(key -> key.getStatus() == LicenseKeyStatus.RESERVED);
        assertThat(all).extracting(LicenseKey::getOrderItemId).doesNotHaveDuplicates().hasSize(5);
    }
}
