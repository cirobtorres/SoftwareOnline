package br.com.softwareonline.store.service.license;

import br.com.softwareonline.store.domain.LicenseKey;
import br.com.softwareonline.store.domain.LicenseKeyStatus;
import br.com.softwareonline.store.domain.OrderStatus;
import br.com.softwareonline.store.domain.Product;
import br.com.softwareonline.store.domain.PurchaseOrder;
import br.com.softwareonline.store.dto.admin.AdminLicenseKeyResponse;
import br.com.softwareonline.store.dto.admin.PageResponse;
import br.com.softwareonline.store.dto.admin.ProductStockResponse;
import br.com.softwareonline.store.event.OrderStatusChangedEvent;
import br.com.softwareonline.store.event.PaymentStatusChangedEvent;
import br.com.softwareonline.store.exception.LicenseKeyNotRevocableException;
import br.com.softwareonline.store.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** Allocation after payment, idempotency, AWAITING_STOCK, revocation, delivery and masked listing. */
class LicenseAllocationDataJpaTest extends LicenseDataJpaTestBase {

    final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    final StockAlertNotifier stockAlerts = mock(StockAlertNotifier.class);

    LicenseAllocator allocator;
    OrderService orderService;
    AwaitingStockService awaitingStock;
    AdminLicenseKeyService admin;
    Product autocad;

    @BeforeEach
    void setUp() {
        allocator = new LicenseAllocator(keys, products, clock);
        orderService = new OrderService(carts, orders, allocator, new LicenseStock(keys), stockAlerts, events);
        awaitingStock = new AwaitingStockService(orders, new AwaitingStockFulfiller(orders, allocator, events));
        admin = new AdminLicenseKeyService(keys, products, em, clock);
        autocad = product("autocad");
    }

    private static PaymentStatusChangedEvent approved(PurchaseOrder order) {
        return new PaymentStatusChangedEvent(order.getId().toString(), "pay-1", 1L, "APPROVED", order.getTotal(), "BRL",
                order.getPayerEmail(), "2026-11-27T12:00:00Z");
    }

    private PurchaseOrder reload(PurchaseOrder order) {
        em.flush();
        em.clear();
        return orders.findWithItemsById(order.getId()).orElseThrow();
    }

    private List<OrderStatusChangedEvent> published() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events, org.mockito.Mockito.atLeast(0)).publishEvent(captor.capture());
        return captor.getAllValues().stream()
                .filter(OrderStatusChangedEvent.class::isInstance).map(OrderStatusChangedEvent.class::cast).toList();
    }

    // ---------------------------------------------------------------- allocation

    @Test
    void paymentReservesOneKeyPerUnitOldestFirstAndSendsThemEncrypted() {
        LicenseKey first = stock(autocad, "KEY-AAAA-0001");
        LicenseKey second = stock(autocad, "KEY-AAAA-0002");
        LicenseKey third = stock(autocad, "KEY-AAAA-0003");
        PurchaseOrder order = order(autocad, 2);

        orderService.applyPaymentEvent(approved(order));

        PurchaseOrder paid = reload(order);
        assertThat(paid.getStatus()).isEqualTo(OrderStatus.PAID);
        UUID itemId = paid.getItems().getFirst().getId();
        assertThat(keys.findByOrderItemIdIn(List.of(itemId)))
                .extracting(LicenseKey::getId, LicenseKey::getUnitIndex, LicenseKey::getStatus)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(first.getId(), 1, LicenseKeyStatus.RESERVED),
                        org.assertj.core.groups.Tuple.tuple(second.getId(), 2, LicenseKeyStatus.RESERVED));
        assertThat(keys.findById(third.getId()).orElseThrow().getStatus()).isEqualTo(LicenseKeyStatus.AVAILABLE);

        // Event v2 with the keys ENCRYPTED: only who has the AES key reads them
        OrderStatusChangedEvent event = published().getFirst();
        assertThat(event.schemaVersion()).isEqualTo(2);
        assertThat(event.status()).isEqualTo("PAID");
        assertThat(event.licensesIssued()).isTrue();
        assertThat(event.licenses()).hasSize(2).allSatisfy(license -> {
            assertThat(license.ciphertext()).doesNotContain("KEY-AAAA");
            String plain = cipher.decrypt(UUID.fromString(license.licenseKeyId()),
                    Base64.getDecoder().decode(license.ciphertext()), Base64.getDecoder().decode(license.nonce()));
            assertThat(plain).startsWith("KEY-AAAA-000");
        });
        assertThat(event.toString()).doesNotContain(event.licenses().getFirst().ciphertext());
    }

    @Test
    void reprocessingThePaymentNeverAllocatesAgain() {
        stock(autocad, "KEY-AAAA-0001");
        stock(autocad, "KEY-AAAA-0002");
        stock(autocad, "KEY-AAAA-0003");
        PurchaseOrder order = order(autocad, 2);

        orderService.applyPaymentEvent(approved(order));
        orderService.applyPaymentEvent(approved(order)); // webhook retry / redelivered message
        em.flush();

        assertThat(count(autocad, LicenseKeyStatus.RESERVED)).isEqualTo(2);
        assertThat(published()).hasSize(1);

        // Even calling the allocator directly again only returns what the order already has
        PurchaseOrder paid = orders.findByIdForUpdate(order.getId()).orElseThrow();
        LicenseAllocator.Allocation again = allocator.allocate(paid);
        assertThat(again.complete()).isTrue();
        assertThat(again.keys()).hasSize(2);
        assertThat(count(autocad, LicenseKeyStatus.RESERVED)).isEqualTo(2);
        assertThat(count(autocad, LicenseKeyStatus.AVAILABLE)).isEqualTo(1);
    }

    @Test
    void theDatabaseRefusesASecondKeyForTheSameUnit() {
        stock(autocad, "KEY-AAAA-0001");
        PurchaseOrder order = order(autocad, 1);
        orderService.applyPaymentEvent(approved(order));
        UUID itemId = reload(order).getItems().getFirst().getId();

        LicenseKey intruder = stock(autocad, "KEY-AAAA-0002");
        intruder.reserve(itemId, 1, clock.instant());
        assertThatThrownBy(() -> keys.saveAndFlush(intruder)).isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------------------------------------------------------------- out of stock

    @Test
    void withoutStockTheOrderAwaitsAndIsServedAfterTheImport() {
        stock(autocad, "KEY-AAAA-0001");
        PurchaseOrder order = order(autocad, 2);

        orderService.applyPaymentEvent(approved(order));

        assertThat(reload(order).getStatus()).isEqualTo(OrderStatus.AWAITING_STOCK);
        assertThat(reload(order).getPaidAt()).isNotNull();
        assertThat(count(autocad, LicenseKeyStatus.RESERVED)).isZero(); // all or nothing
        verify(stockAlerts).orderAwaitingStock(any(), org.mockito.ArgumentMatchers.eq(Map.of("Produto autocad", 1)));
        assertThat(published()).singleElement().satisfies(event -> {
            assertThat(event.status()).isEqualTo("AWAITING_STOCK");
            assertThat(event.licenses()).isEmpty();
        });

        // Nothing changes while the stock is still short
        assertThat(awaitingStock.fulfillWaitingOrders()).isZero();

        stock(autocad, "KEY-AAAA-0002");
        assertThat(awaitingStock.fulfillWaitingOrders()).isEqualTo(1);

        assertThat(reload(order).getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(count(autocad, LicenseKeyStatus.RESERVED)).isEqualTo(2);
        assertThat(published()).extracting(OrderStatusChangedEvent::status).containsExactly("AWAITING_STOCK", "PAID");
        assertThat(awaitingStock.fulfillWaitingOrders()).isZero(); // served once
    }

    @Test
    void refundedWhileWaitingIsNotServedLater() {
        PurchaseOrder order = order(autocad, 1);
        orderService.applyPaymentEvent(approved(order));
        orderService.applyPaymentEvent(new PaymentStatusChangedEvent(order.getId().toString(), "pay-1", 1L, "REFUNDED",
                order.getTotal(), "BRL", order.getPayerEmail(), "2026-11-27T13:00:00Z"));

        stock(autocad, "KEY-AAAA-0001");
        assertThat(awaitingStock.fulfillWaitingOrders()).isZero();
        assertThat(count(autocad, LicenseKeyStatus.AVAILABLE)).isEqualTo(1);
    }

    // ---------------------------------------------------------------- revocation, delivery, listing

    @Test
    void onlyAvailableKeysCanBeRevokedAndRevokedKeysAreNeverSold() {
        LicenseKey revoked = stock(autocad, "KEY-AAAA-0001");
        LicenseKey sold = stock(autocad, "KEY-AAAA-0002");

        assertThat(admin.revoke(revoked.getId(), null).status()).isEqualTo("REVOKED");
        assertThatThrownBy(() -> admin.revoke(revoked.getId(), null)).isInstanceOf(LicenseKeyNotRevocableException.class);

        PurchaseOrder order = order(autocad, 1);
        orderService.applyPaymentEvent(approved(order));
        assertThat(keys.findById(sold.getId()).orElseThrow().getStatus()).isEqualTo(LicenseKeyStatus.RESERVED);
        assertThatThrownBy(() -> admin.revoke(sold.getId(), null)).isInstanceOf(LicenseKeyNotRevocableException.class);
    }

    @Test
    void deliveryCallbackMarksOnlyThisOrdersKeysAndIsIdempotent() {
        LicenseKey mine = stock(autocad, "KEY-AAAA-0001");
        LicenseKey other = stock(autocad, "KEY-AAAA-0002");
        PurchaseOrder order = order(autocad, 1);
        PurchaseOrder otherOrder = order(autocad, 1);
        orderService.applyPaymentEvent(approved(order));
        orderService.applyPaymentEvent(approved(otherOrder));

        assertThat(admin.markDelivered(order.getId(), List.of(mine.getId(), other.getId()))).isEqualTo(1);
        assertThat(admin.markDelivered(order.getId(), List.of(mine.getId()))).isZero(); // retried callback

        assertThat(keys.findById(mine.getId()).orElseThrow().getStatus()).isEqualTo(LicenseKeyStatus.DELIVERED);
        assertThat(keys.findById(mine.getId()).orElseThrow().getDeliveredAt()).isNotNull();
        assertThat(keys.findById(other.getId()).orElseThrow().getStatus()).isEqualTo(LicenseKeyStatus.RESERVED);
    }

    @Test
    void listingIsMaskedWithStatusAndOrder() {
        stock(autocad, "KEY-AAAA-0001");
        stock(autocad, "KEY-BBBB-0002");
        PurchaseOrder order = order(autocad, 1);
        orderService.applyPaymentEvent(approved(order));
        em.flush();
        em.clear();

        PageResponse<AdminLicenseKeyResponse> page = admin.list(autocad.getId(), null, 0, 20);

        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(page.content()).extracting(AdminLicenseKeyResponse::maskedKey).containsExactlyInAnyOrder("••••0001", "••••0002");
        assertThat(page.content()).allSatisfy(key -> assertThat(key.maskedKey()).doesNotContain("KEY-"));
        AdminLicenseKeyResponse reserved = page.content().stream().filter(key -> key.status().equals("RESERVED")).findFirst().orElseThrow();
        assertThat(reserved.orderId()).isEqualTo(order.getId());
        assertThat(reserved.orderReference()).hasSize(8);

        assertThat(admin.list(autocad.getId(), LicenseKeyStatus.AVAILABLE, 0, 20).totalElements()).isEqualTo(1);

        ProductStockResponse stock = admin.stock().stream().filter(s -> s.productId().equals(autocad.getId())).findFirst().orElseThrow();
        assertThat(stock.available()).isEqualTo(1);
        assertThat(stock.reserved()).isEqualTo(1);
    }

    @Test
    void stockCountsOnlyAvailableKeys() {
        LicenseStock licenseStock = new LicenseStock(keys);
        Product empty = product("vazio");
        stock(autocad, "KEY-AAAA-0001");
        LicenseKey revoked = stock(autocad, "KEY-AAAA-0002");
        keys.revokeIfAvailable(revoked.getId(), clock.instant());

        assertThat(licenseStock.available(autocad.getId())).isEqualTo(1);
        assertThat(licenseStock.available(empty.getId())).isZero();
        verify(stockAlerts, never()).orderAwaitingStock(any(), any());
        verify(events, times(0)).publishEvent(any(Object.class));
    }
}
