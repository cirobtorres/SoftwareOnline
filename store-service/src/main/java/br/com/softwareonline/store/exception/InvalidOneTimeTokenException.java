package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

/** E-mail link token unknown, expired, already used or of another purpose. */
public class InvalidOneTimeTokenException extends StoreException {
    public InvalidOneTimeTokenException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Link inválido", "Este link é inválido ou expirou. Peça um novo.", null);
    }
}
