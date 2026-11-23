package br.com.softwareonline.store.event;

import java.math.BigDecimal;

/**
 * Evento publicado pelo payment-service no RabbitMQ (exchange payment.events).
 * Cópia do record de lá: cada serviço tem a sua, e o contrato é o JSON.
 */
public record PaymentStatusChangedEvent(
        String orderId,
        String paymentId,
        Long mercadoPagoPaymentId,
        String status,
        BigDecimal amount,
        String currency,
        String payerEmail,
        String occurredAt
) {}
