package br.com.softwareonline.payment.service;

import br.com.softwareonline.payment.domain.Payment;
import br.com.softwareonline.payment.domain.PaymentStatus;
import br.com.softwareonline.payment.dto.CheckoutRequest;
import br.com.softwareonline.payment.dto.OrderSnapshot;
import br.com.softwareonline.payment.exception.OrderNotPayableException;
import br.com.softwareonline.payment.exception.PaymentAlreadyApprovedException;
import br.com.softwareonline.payment.exception.StoreServiceException;
import br.com.softwareonline.payment.gateway.GatewayPreference;
import br.com.softwareonline.payment.gateway.MercadoPagoGateway;
import br.com.softwareonline.payment.gateway.OrderClient;
import br.com.softwareonline.payment.gateway.PaymentGateway;
import br.com.softwareonline.payment.repository.PaymentRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class CheckoutService {
    private final PaymentRepository repository;
    private final PaymentGateway gateway;
    private final OrderClient orderClient;

    public CheckoutService(
            PaymentRepository repository,
            PaymentGateway gateway,
            OrderClient orderClient
    ) {
        this.repository = repository;
        this.gateway = gateway;
        this.orderClient = orderClient;
    }

    // Do not @Transactional
    public CheckoutResult createCheckout(CheckoutRequest request) {
        // Idempotent
        var existing = repository.findByOrderId(request.orderId());

        if (existing.isPresent()) {
            return reuse(existing.get());
        }

        // O que cobrar (itens, preços, e-mail) vem do store-service, nunca do chamador.
        // Pedido inexistente => OrderNotFoundException (404) e nada é criado no Mercado Pago
        OrderSnapshot order = orderClient.findById(request.orderId());

        if (!request.orderId().equals(order.orderId())) {
            throw new StoreServiceException("O store-service devolveu um pedido diferente do solicitado", null);
        }
        if (!order.canBePaid()) {
            throw new OrderNotPayableException(order.orderId(), order.status());
        }

        GatewayPreference preference = gateway.createPreference(order);

        Payment payment = Payment.create(
                order.orderId(),
                preference.id(),
                preference.initPoint(),
                order.total(),
                MercadoPagoGateway.CURRENCY,
                order.payerEmail());

        try {
            return new CheckoutResult(repository.saveAndFlush(payment), true);
        } catch (DataIntegrityViolationException e) {
            return reuse(repository.findByOrderId(request.orderId()).orElseThrow(() -> e));
        }
    }

    private CheckoutResult reuse(Payment payment) {
        if (payment.getStatus() == PaymentStatus.APPROVED) {
            throw new PaymentAlreadyApprovedException(payment.getOrderId());
        }
        return new CheckoutResult(payment, false);
    }
}