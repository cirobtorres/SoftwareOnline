package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

/** A rotated refresh token came back outside the tolerance window: the whole family was revoked. */
public class RefreshReuseDetectedException extends StoreException {
    public RefreshReuseDetectedException() {
        super(HttpStatus.UNAUTHORIZED, "REFRESH_REUSE_DETECTED", "Sessão encerrada", "Faça login novamente.", null);
    }
}
