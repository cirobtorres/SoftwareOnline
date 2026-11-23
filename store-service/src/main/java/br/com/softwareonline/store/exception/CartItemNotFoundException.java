package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class CartItemNotFoundException extends StoreException {
    public CartItemNotFoundException(Object productId) {
        super(HttpStatus.NOT_FOUND, "Item não encontrado no carrinho", "O produto " + productId + " não está no carrinho", null);
    }
}
