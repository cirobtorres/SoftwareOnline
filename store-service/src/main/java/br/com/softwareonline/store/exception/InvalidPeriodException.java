package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class InvalidPeriodException extends StoreException {
    public InvalidPeriodException() {
        super(HttpStatus.BAD_REQUEST, "Período inválido", "A data inicial não pode ser depois da data final.", null);
    }
}
