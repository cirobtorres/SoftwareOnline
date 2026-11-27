package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class UserNotFoundException extends StoreException {
    public UserNotFoundException() {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", "Não encontrado", "Usuário não encontrado.", null);
    }
}
