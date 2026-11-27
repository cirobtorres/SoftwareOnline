package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

/** Same answer for every login failure (wrong password, unknown e-mail, locked, disabled, not verified). */
public class InvalidCredentialsException extends StoreException {
    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Não foi possível entrar", "E-mail ou senha inválidos.", null);
    }
}
