package br.com.softwareonline.payment.dto;

import br.com.softwareonline.payment.domain.Payment;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
        String orderId,
        String paymentId,
        String status,
        String statusDetail,
        BigDecimal amount,
        String currency,
        Long mercadoPagoPaymentId,
        Instant updatedAt
) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getOrderId(),
                payment.getId().toString(),
                payment.getStatus().name(),
                payment.getStatusDetail(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getMpPaymentId(),
                payment.getUpdatedAt());
    }
}
