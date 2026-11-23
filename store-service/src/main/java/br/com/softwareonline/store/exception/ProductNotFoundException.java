package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class ProductNotFoundException extends StoreException {
    public ProductNotFoundException(String reference) {
        super(HttpStatus.NOT_FOUND, "Produto não encontrado", "Produto não encontrado: " + reference, null);
    }
}
