package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class ProductSlugTakenException extends StoreException {
    public ProductSlugTakenException(String slug) {
        super(HttpStatus.CONFLICT, "Slug em uso", "Já existe um produto com o slug \"" + slug + "\".", null);
    }
}
