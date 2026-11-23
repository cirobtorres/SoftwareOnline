package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class CartNotFoundException extends StoreException {
    public CartNotFoundException(Object cartId) {
        super(HttpStatus.NOT_FOUND, "Carrinho não encontrado", "Carrinho não encontrado: " + cartId, null);
    }
}
