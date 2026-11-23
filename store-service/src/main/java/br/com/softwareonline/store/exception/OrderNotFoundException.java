package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class OrderNotFoundException extends StoreException {
    public OrderNotFoundException(String reference) {
        super(HttpStatus.NOT_FOUND, "Pedido não encontrado", "Pedido não encontrado: " + reference, null);
    }
}
