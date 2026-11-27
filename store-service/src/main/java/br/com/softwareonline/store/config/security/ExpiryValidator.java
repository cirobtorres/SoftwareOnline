package br.com.softwareonline.store.config.security;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * exp check (replaces JwtTimestampValidator). Its error description is the stable code
 * TOKEN_EXPIRED, which the entry point turns into {@code "code": "TOKEN_EXPIRED"}: that is the
 * signal for the web to refresh and retry once.
 */
public class ExpiryValidator implements OAuth2TokenValidator<Jwt> {
    public static final String EXPIRED = "TOKEN_EXPIRED";
    private static final Duration CLOCK_SKEW = Duration.ofSeconds(5);

    private final Clock clock;

    public ExpiryValidator(Clock clock) {
        this.clock = clock;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Instant expiresAt = jwt.getExpiresAt();
        if (expiresAt == null) {
            return OAuth2TokenValidatorResult.failure(new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "exp ausente", null));
        }
        if (!clock.instant().isBefore(expiresAt.plus(CLOCK_SKEW))) {
            return OAuth2TokenValidatorResult.failure(new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, EXPIRED, null));
        }
        return OAuth2TokenValidatorResult.success();
    }
}
