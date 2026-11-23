package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class OrderNotPayableException extends StoreException {
    public OrderNotPayableException(String status) {
        super(HttpStatus.CONFLICT, "Pedido não pode ser pago", "O pedido já foi finalizado (status " + status + ")", null);
    }
}
