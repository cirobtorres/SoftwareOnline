package br.com.softwareonline.store.service.license;

import br.com.softwareonline.store.domain.PurchaseOrder;
import br.com.softwareonline.store.event.OrderStatusChangedEvent;
import br.com.softwareonline.store.repository.PurchaseOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** One AWAITING_STOCK order, one transaction (a failure in one order does not undo the others). */
@Component
public class AwaitingStockFulfiller {
    private static final Logger log = LoggerFactory.getLogger(AwaitingStockFulfiller.class);

    private final PurchaseOrderRepository orders;
    private final LicenseAllocator allocator;
    private final ApplicationEventPublisher events;

    public AwaitingStockFulfiller(PurchaseOrderRepository orders, LicenseAllocator allocator, ApplicationEventPublisher events) {
        this.orders = orders;
        this.allocator = allocator;
        this.events = events;
    }

    /** @return true if the order became PAID now */
    @Transactional
    public boolean tryFulfill(UUID orderId) {
        // Same lock as the payment events: a refund arriving now waits (or wins) cleanly
        PurchaseOrder order = orders.findByIdForUpdate(orderId).orElse(null);
        if (order == null || order.getStatus() != br.com.softwareonline.store.domain.OrderStatus.AWAITING_STOCK) {
            return false;
        }
        LicenseAllocator.Allocation allocation = allocator.allocate(order);
        if (!allocation.complete()) {
            return false;
        }
        order.fulfillAwaitingStock();
        events.publishEvent(OrderStatusChangedEvent.from(order, allocation.keys()));
        log.info("Order {} left AWAITING_STOCK: keys reserved", orderId);
        return true;
    }
}
