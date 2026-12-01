package br.com.softwareonline.store.service.license;

import br.com.softwareonline.store.repository.PurchaseOrderRepository;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Serves the AWAITING_STOCK orders automatically (SPEC §8.4), oldest payment first:
 * - right after every key import;
 * - every 5 minutes, as a safety net (crash between the import and this step, concurrent imports).
 * An order that still cannot be fully served does not block the next ones (they may be other
 * products). Not transactional itself: each order runs in its own transaction.
 */
@Service
public class AwaitingStockService {
    private static final Logger log = LoggerFactory.getLogger(AwaitingStockService.class);
    private static final int BATCH = 100;

    private final PurchaseOrderRepository orders;
    private final AwaitingStockFulfiller fulfiller;

    public AwaitingStockService(PurchaseOrderRepository orders, AwaitingStockFulfiller fulfiller) {
        this.orders = orders;
        this.fulfiller = fulfiller;
    }

    /** @return how many orders became PAID */
    public int fulfillWaitingOrders() {
        List<UUID> waiting = orders.findIdsAwaitingStock(PageRequest.of(0, BATCH));
        int fulfilled = 0;
        for (UUID orderId : waiting) {
            try {
                if (fulfiller.tryFulfill(orderId)) {
                    fulfilled++;
                }
            } catch (RuntimeException e) {
                log.error("Could not serve AWAITING_STOCK order {}: {}", orderId, e.getMessage());
            }
        }
        if (fulfilled > 0) {
            log.info("{} AWAITING_STOCK order(s) served", fulfilled);
        }
        return fulfilled;
    }

    @Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT1M")
    @SchedulerLock(name = "awaiting-stock", lockAtMostFor = "PT10M")
    public void scheduled() {
        fulfillWaitingOrders();
    }
}
