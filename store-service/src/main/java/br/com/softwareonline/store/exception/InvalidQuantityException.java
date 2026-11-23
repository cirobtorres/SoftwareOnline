package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class InvalidQuantityException extends StoreException {
    public InvalidQuantityException(int max) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "Quantidade inválida", "A quantidade por produto deve ficar entre 1 e " + max, null);
    }
}
