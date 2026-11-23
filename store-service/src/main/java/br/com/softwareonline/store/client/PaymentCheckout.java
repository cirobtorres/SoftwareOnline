package br.com.softwareonline.store.client;

/** Resposta do POST /api/payments do payment-service (mesmos nomes do CheckoutResponse de lá). */
public record PaymentCheckout(
        String orderId,
        String paymentId,
        String status,
        String preferenceId,
        String checkoutUrl
) {}
