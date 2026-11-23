package br.com.softwareonline.payment.service;

import br.com.softwareonline.payment.domain.Payment;
import br.com.softwareonline.payment.domain.PaymentStatus;
import br.com.softwareonline.payment.event.PaymentStatusChangedEvent;
import br.com.softwareonline.payment.gateway.GatewayPayment;
import br.com.softwareonline.payment.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentUpdateService {
    private static final Logger log = LoggerFactory.getLogger(PaymentUpdateService.class);

    private final PaymentRepository repository;
    private final ApplicationEventPublisher events;

    public PaymentUpdateService(PaymentRepository repository, ApplicationEventPublisher events) {
        this.repository = repository;
        this.events = events;
    }

    @Transactional
    public void apply(GatewayPayment gatewayPayment) {
        PaymentStatus newStatus = PaymentStatus.fromMercadoPago(gatewayPayment.status()).orElse(null);
        if (newStatus == null) {
            log.warn("Status desconhecido do Mercado Pago: {}", gatewayPayment.status());
            return;
        }

        String orderId = gatewayPayment.externalReference();
        if (orderId == null || orderId.isBlank()) {
            log.warn("Pagamento {} sem external_reference, ignorado", gatewayPayment.id());
            return;
        }

        Payment payment = repository.findByOrderIdForUpdate(orderId).orElse(null);
        if (payment == null) {
            log.warn("Pagamento {} aponta para pedido inexistente: {}", gatewayPayment.id(), orderId);
            return;
        }

        boolean statusChanged = payment.applyMercadoPagoPayment(
                gatewayPayment.id(), newStatus, gatewayPayment.statusDetail());

        if (statusChanged) {
            // O listener só dispara depois do commit desta transação
            events.publishEvent(PaymentStatusChangedEvent.from(payment));
        }
    }
}
