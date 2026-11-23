package br.com.softwareonline.store.service;

import br.com.softwareonline.store.client.PaymentCheckout;
import br.com.softwareonline.store.client.PaymentClient;
import br.com.softwareonline.store.dto.CheckoutRequest;
import org.springframework.stereotype.Service;

@Service
public class CheckoutService {
    private final OrderService orderService;
    private final PaymentClient paymentClient;

    public CheckoutService(OrderService orderService, PaymentClient paymentClient) {
        this.orderService = orderService;
        this.paymentClient = paymentClient;
    }

    // Do not @Transactional: não segure conexão com o banco enquanto espera outro serviço (HTTP).
    // O pedido é salvo e confirmado ANTES de chamar o payment, porque o payment vai buscá-lo no store.
    public CheckoutResult checkout(CheckoutRequest request) {
        OrderRef order = orderService.getOrCreateFromCart(request.cartId(), request.payerEmail());

        // O payment-service é idempotente por orderId: se esta chamada falhar, o cliente repete o
        // checkout com o mesmo carrinho e recebe o mesmo pedido, sem duplicar nada
        PaymentCheckout payment = paymentClient.createCheckout(order.id().toString());

        return new CheckoutResult(order, payment.checkoutUrl());
    }
}
