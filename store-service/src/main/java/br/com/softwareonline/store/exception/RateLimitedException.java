package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class RateLimitedException extends StoreException {
    public RateLimitedException() {
        super(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Muitas tentativas",
                "Muitas tentativas. Aguarde alguns minutos e tente de novo.", null);
    }
}
