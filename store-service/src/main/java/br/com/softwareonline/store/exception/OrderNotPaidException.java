package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class OrderNotPaidException extends StoreException {
    public OrderNotPaidException(String orderId, String status) {
        super(HttpStatus.CONFLICT, "Pedido não pago",
                "O pedido " + orderId + " não está pago (status " + status + ")", null);
    }
}
