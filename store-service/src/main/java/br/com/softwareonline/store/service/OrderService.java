package br.com.softwareonline.store.service;

import br.com.softwareonline.store.domain.*;
import br.com.softwareonline.store.dto.OrderResponse;
import br.com.softwareonline.store.dto.OrderSnapshotResponse;
import br.com.softwareonline.store.event.OrderStatusChangedEvent;
import br.com.softwareonline.store.event.PaymentStatusChangedEvent;
import br.com.softwareonline.store.exception.*;
import br.com.softwareonline.store.repository.CartRepository;
import br.com.softwareonline.store.repository.PurchaseOrderRepository;
import br.com.softwareonline.store.service.license.LicenseAllocator;
import br.com.softwareonline.store.service.license.LicenseStock;
import br.com.softwareonline.store.service.license.StockAlertNotifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
public class OrderService {
    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final CartRepository carts;
    private final PurchaseOrderRepository orders;
    private final LicenseAllocator allocator;
    private final LicenseStock stock;
    private final StockAlertNotifier stockAlerts;
    private final ApplicationEventPublisher events;

    public OrderService(
            CartRepository carts,
            PurchaseOrderRepository orders,
            LicenseAllocator allocator,
            LicenseStock stock,
            StockAlertNotifier stockAlerts,
            ApplicationEventPublisher events
    ) {
        this.carts = carts;
        this.orders = orders;
        this.allocator = allocator;
        this.stock = stock;
        this.stockAlerts = stockAlerts;
        this.events = events;
    }

    /**
     * Transforma o carrinho em pedido. Repetível: se o carrinho já virou pedido (ex.: o cliente
     * clicou duas vezes ou o payment-service estava fora do ar), devolve o mesmo pedido.
     */
    @Transactional
    public OrderRef getOrCreateFromCart(UUID cartId, String payerEmail) {
        // Trava o carrinho: dois checkouts simultâneos não criam dois pedidos
        Cart cart = carts.findByIdForUpdate(cartId)
                .orElseThrow(() -> new CartNotFoundException(cartId));

        PurchaseOrder existing = orders.findByCartId(cartId).orElse(null);
        if (existing != null) {
            if (existing.getStatus() != OrderStatus.PENDING_PAYMENT) {
                throw new OrderNotPayableException(existing.getStatus().name());
            }
            return OrderRef.of(existing, false);
        }

        if (cart.getStatus() != CartStatus.ACTIVE) {
            throw new CartNotActiveException(cartId);
        }
        if (cart.getItems().isEmpty()) {
            throw new EmptyCartException(cartId);
        }
        // Produto pode ter sido desativado, excluído ou ficado sem chaves depois de entrar no carrinho.
        // O estoque pode acabar entre o checkout e o pagamento: aí o pedido vira AWAITING_STOCK
        for (CartItem item : cart.getItems()) {
            if (!item.getProduct().isAvailable()) {
                throw new ProductUnavailableException(item.getProduct().getName());
            }
        }
        Map<UUID, Long> available = stock.available(cart.getItems().stream().map(item -> item.getProduct().getId()).toList());
        for (CartItem item : cart.getItems()) {
            if (available.getOrDefault(item.getProduct().getId(), 0L) < item.getQuantity()) {
                throw new OutOfStockException(item.getProduct().getName());
            }
        }

        PurchaseOrder order = orders.save(PurchaseOrder.fromCart(cart, payerEmail));
        cart.markCheckedOut();
        return OrderRef.of(order, true);
    }

    @Transactional(readOnly = true)
    public OrderResponse findByPublicToken(UUID publicToken) {
        return orders.findWithItemsByPublicToken(publicToken)
                .map(OrderResponse::from)
                .orElseThrow(() -> new OrderNotFoundException(publicToken.toString()));
    }

    /** Usado pelo payment-service (endpoint interno) para saber O QUE cobrar. */
    @Transactional(readOnly = true)
    public OrderSnapshotResponse findSnapshot(UUID orderId) {
        return orders.findWithItemsById(orderId)
                .map(OrderSnapshotResponse::from)
                .orElseThrow(() -> new OrderNotFoundException(orderId.toString()));
    }

    /**
     * Reage ao evento "status do pagamento mudou" vindo do RabbitMQ.
     * Idempotente: o mesmo evento chegando duas vezes não causa efeito extra (a linha do pedido é
     * travada, só PENDING_PAYMENT confirma pagamento e a alocação só preenche unidades sem chave).
     * Não lança exceção para casos "esperados" (pedido inexistente, evento sem efeito): lançar faria
     * o RabbitMQ reentregar a mesma mensagem sem nunca conseguir processá-la.
     */
    @Transactional
    public void applyPaymentEvent(PaymentStatusChangedEvent event) {
        UUID orderId;
        try {
            orderId = UUID.fromString(event.orderId());
        } catch (IllegalArgumentException | NullPointerException e) {
            log.warn("Evento de pagamento com orderId inválido: {}", event.orderId());
            return;
        }

        PurchaseOrder order = orders.findByIdForUpdate(orderId).orElse(null);
        if (order == null) {
            log.warn("Evento de pagamento para pedido inexistente: {}", orderId);
            return;
        }

        order.registerPaymentStatus(event.status());

        String status = event.status() == null ? "" : event.status();
        switch (status) {
            case "APPROVED" -> {
                // Defesa extra: o valor aprovado no Mercado Pago tem que ser o total do pedido
                if (!order.totalMatches(event.amount())) {
                    log.error("Valor aprovado diverge do total: pedido={} total={} aprovado={}. Pedido NÃO marcado como pago",
                            orderId, order.getTotal(), event.amount());
                } else if (order.isPaymentConfirmable()) {
                    // Same transaction as the status change: the order and its RESERVED keys commit together
                    LicenseAllocator.Allocation allocation = allocator.allocate(order);
                    order.confirmPayment(allocation.complete());
                    log.info("Pedido {} com pagamento confirmado: {}", orderId, order.getStatus());
                    if (allocation.complete()) {
                        // Keys go ENCRYPTED in the event; the listener only fires after this transaction commits
                        events.publishEvent(OrderStatusChangedEvent.from(order, allocation.keys()));
                    } else {
                        events.publishEvent(OrderStatusChangedEvent.from(order));
                        stockAlerts.orderAwaitingStock(order, allocation.missing());
                    }
                }
            }
            case "REFUNDED", "CHARGED_BACK" -> {
                if (order.markRefunded()) {
                    log.info("Pedido {} estornado ({})", orderId, status);
                    events.publishEvent(OrderStatusChangedEvent.from(order));
                }
            }
            default -> { }
        }
    }
}
