package br.com.softwareonline.store.client;

public interface PaymentClient {

    /** Pede ao payment-service o checkout (link de pagamento) do pedido. Idempotente por orderId. */
    PaymentCheckout createCheckout(String orderId);
}
