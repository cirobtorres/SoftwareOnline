package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class ProductUnavailableException extends StoreException {
    public ProductUnavailableException(String productName) {
        super(HttpStatus.CONFLICT, "Produto indisponível", "O produto \"" + productName + "\" não está disponível para compra", null);
    }
}
