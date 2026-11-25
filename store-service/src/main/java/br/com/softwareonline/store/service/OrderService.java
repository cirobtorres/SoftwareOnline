package br.com.softwareonline.store.service;

import br.com.softwareonline.store.domain.*;
import br.com.softwareonline.store.dto.OrderResponse;
import br.com.softwareonline.store.dto.OrderSnapshotResponse;
import br.com.softwareonline.store.event.OrderStatusChangedEvent;
import br.com.softwareonline.store.event.PaymentStatusChangedEvent;
import br.com.softwareonline.store.exception.*;
import br.com.softwareonline.store.repository.CartRepository;
import br.com.softwareonline.store.repository.PurchaseOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class OrderService {
    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final CartRepository carts;
    private final PurchaseOrderRepository orders;
    private final LicenseService licenses;
    private final ApplicationEventPublisher events;

    public OrderService(
            CartRepository carts,
            PurchaseOrderRepository orders,
            LicenseService licenses,
            ApplicationEventPublisher events
    ) {
        this.carts = carts;
        this.orders = orders;
        this.licenses = licenses;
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
        // Produto pode ter sido desativado ou excluído depois de entrar no carrinho
        for (CartItem item : cart.getItems()) {
            if (!item.getProduct().isAvailable()) {
                throw new ProductUnavailableException(item.getProduct().getName());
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
     * Idempotente: o mesmo evento chegando duas vezes não causa efeito extra.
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
                } else if (order.markPaid()) {
                    // Same transaction as the status change: PAID and the reserved keys commit together
                    boolean licensesIssued = licenses.allocate(order);
                    log.info("Pedido {} pago (chaves entregues: {})", orderId, licensesIssued);
                    // The listener only fires after this transaction commits
                    events.publishEvent(OrderStatusChangedEvent.from(order, licensesIssued));
                }
            }
            case "REFUNDED", "CHARGED_BACK" -> {
                if (order.markRefunded()) {
                    log.info("Pedido {} estornado ({})", orderId, status);
                    events.publishEvent(OrderStatusChangedEvent.from(order, false));
                }
            }
            default -> { }
        }
    }
}
