package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class EmptyCartException extends StoreException {
    public EmptyCartException(Object cartId) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "Carrinho vazio", "O carrinho " + cartId + " não tem itens", null);
    }
}
