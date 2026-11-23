package br.com.softwareonline.payment.event;

import br.com.softwareonline.payment.domain.Payment;

import java.math.BigDecimal;
import java.time.Instant;

/** Evento publicado no RabbitMQ sempre que o status de um pagamento muda. */
public record PaymentStatusChangedEvent(
        String orderId,
        String paymentId,
        Long mercadoPagoPaymentId,
        String status,
        BigDecimal amount,
        String currency,
        String payerEmail,
        String occurredAt
) {
    public static PaymentStatusChangedEvent from(Payment payment) {
        return new PaymentStatusChangedEvent(
                payment.getOrderId(),
                payment.getId().toString(),
                payment.getMpPaymentId(),
                payment.getStatus().name(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getPayerEmail(),
                Instant.now().toString());
    }
}
