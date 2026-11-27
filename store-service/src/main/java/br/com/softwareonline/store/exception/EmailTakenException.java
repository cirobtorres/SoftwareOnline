package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class EmailTakenException extends StoreException {
    public EmailTakenException() {
        super(HttpStatus.CONFLICT, "EMAIL_TAKEN", "E-mail já cadastrado", "Já existe um usuário com este e-mail.", null);
    }
}
