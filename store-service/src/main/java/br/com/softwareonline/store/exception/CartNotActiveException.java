package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class CartNotActiveException extends StoreException {
    public CartNotActiveException(Object cartId) {
        super(HttpStatus.CONFLICT, "Carrinho já finalizado", "O carrinho " + cartId + " já foi finalizado e não pode mais ser alterado", null);
    }
}
