package br.com.softwareonline.store.config.security;

import org.springframework.security.core.AuthenticationException;

/** Valid signature, but issued before users.tokens_valid_after, or the user is disabled/gone. */
public class RevokedTokenException extends AuthenticationException {
    public RevokedTokenException(String message) {
        super(message);
    }
}
