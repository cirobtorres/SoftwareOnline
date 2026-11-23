package br.com.softwareonline.payment.exception;

import org.springframework.http.HttpStatus;

public class OrderNotFoundException extends PaymentException {
    public OrderNotFoundException(String orderId) {
        super(HttpStatus.NOT_FOUND, "Pedido não encontrado",
                "O store-service não conhece o pedido " + orderId, null);
    }
}
