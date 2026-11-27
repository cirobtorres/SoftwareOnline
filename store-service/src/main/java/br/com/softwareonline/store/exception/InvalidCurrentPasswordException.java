package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class InvalidCurrentPasswordException extends StoreException {
    public InvalidCurrentPasswordException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_CURRENT_PASSWORD", "Senha atual incorreta", "A senha atual não confere.", null);
    }
}
