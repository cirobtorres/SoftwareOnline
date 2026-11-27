package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

/** Unknown, expired or revoked refresh token (signed out, password changed...). */
public class RefreshTokenInvalidException extends StoreException {
    public RefreshTokenInvalidException() {
        super(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_INVALID", "Sessão encerrada", "Faça login novamente.", null);
    }
}
