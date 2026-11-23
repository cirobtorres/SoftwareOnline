package br.com.softwareonline.payment.dto;

import br.com.softwareonline.payment.domain.Payment;

public record CheckoutResponse(
        String orderId,
        String paymentId,
        String status,
        String preferenceId,
        String checkoutUrl
) {
    public static CheckoutResponse from(Payment payment) {
        return new CheckoutResponse(
                payment.getOrderId(),
                payment.getId().toString(),
                payment.getStatus().name(),
                payment.getPreferenceId(),
                payment.getInitPoint());
    }
}
