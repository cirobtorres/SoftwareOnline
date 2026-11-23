package br.com.softwareonline.store.service;

import br.com.softwareonline.store.domain.LicenseKey;
import br.com.softwareonline.store.domain.OrderItem;
import br.com.softwareonline.store.domain.OrderStatus;
import br.com.softwareonline.store.domain.PurchaseOrder;
import br.com.softwareonline.store.dto.OrderLicensesResponse;
import br.com.softwareonline.store.exception.OrderNotFoundException;
import br.com.softwareonline.store.exception.OrderNotPaidException;
import br.com.softwareonline.store.repository.LicenseKeyRepository;
import br.com.softwareonline.store.repository.PurchaseOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class LicenseService {
    private static final Logger log = LoggerFactory.getLogger(LicenseService.class);

    private final LicenseKeyRepository keys;
    private final PurchaseOrderRepository orders;

    public LicenseService(LicenseKeyRepository keys, PurchaseOrderRepository orders) {
        this.keys = keys;
        this.orders = orders;
    }

    /**
     * Reserves one key per purchased unit. All-or-nothing: if ANY item lacks stock, nothing is
     * assigned and the order stays paid without keys (an operator has to restock and fix it).
     * Runs inside the transaction that marks the order as paid.
     *
     * @return true if every unit received a key
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean allocate(PurchaseOrder order) {
        Map<OrderItem, List<LicenseKey>> reserved = new HashMap<>();

        for (OrderItem item : order.getItems()) {
            List<LicenseKey> available = keys.lockAvailable(item.getProductId(), item.getQuantity());
            if (available.size() < item.getQuantity()) {
                log.error("OUT OF STOCK: order={} product={} needed={} available={}. No key was assigned to this order",
                        order.getId(), item.getProductId(), item.getQuantity(), available.size());
                return false;
            }
            reserved.put(item, available);
        }

        reserved.forEach((item, itemKeys) -> itemKeys.forEach(key -> key.assignTo(item.getId())));
        return true;
    }

    /** Keys of a PAID order, for the notification-service (internal endpoint). */
    @Transactional(readOnly = true)
    public OrderLicensesResponse findByOrderId(UUID orderId) {
        PurchaseOrder order = orders.findWithItemsById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId.toString()));

        // Never hand out keys of an order that is not paid (e.g. refunded in the meantime)
        if (order.getStatus() != OrderStatus.PAID) {
            throw new OrderNotPaidException(orderId.toString(), order.getStatus().name());
        }

        Collection<UUID> itemIds = order.getItems().stream().map(OrderItem::getId).toList();
        Map<UUID, List<String>> keysByItem = new HashMap<>();
        for (LicenseKey key : keys.findByOrderItemIdIn(itemIds)) {
            keysByItem.computeIfAbsent(key.getOrderItemId(), id -> new ArrayList<>()).add(key.getKeyValue());
        }

        List<OrderLicensesResponse.Item> items = order.getItems().stream()
                .map(item -> new OrderLicensesResponse.Item(
                        item.getProductId().toString(),
                        item.getTitle(),
                        item.getQuantity(),
                        keysByItem.getOrDefault(item.getId(), List.of())))
                .toList();

        return new OrderLicensesResponse(order.getId().toString(), items);
    }
}
