package br.com.softwareonline.store.service.auth;

import br.com.softwareonline.store.config.AuthProperties;
import br.com.softwareonline.store.domain.OneTimeToken;
import br.com.softwareonline.store.domain.TokenPurpose;
import br.com.softwareonline.store.exception.InvalidOneTimeTokenException;
import br.com.softwareonline.store.repository.OneTimeTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Single-use tokens of the e-mail links (SPEC §5.3): hash only, one use, 15 min (VERIFY_EMAIL,
 * RESET_PASSWORD) or 48 h (ADMIN_INVITE). Issuing one invalidates the previous ones of the same purpose.
 */
@Service
public class OneTimeTokenService {

    public record IssuedOneTimeToken(String value, Instant expiresAt) {}

    private final OneTimeTokenRepository tokens;
    private final AuthProperties properties;
    private final Clock clock;

    public OneTimeTokenService(OneTimeTokenRepository tokens, AuthProperties properties, Clock clock) {
        this.tokens = tokens;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public IssuedOneTimeToken issue(UUID userId, TokenPurpose purpose) {
        Instant now = clock.instant();
        tokens.invalidateActive(userId, purpose, now);
        String raw = SecureTokens.newToken();
        OneTimeToken saved = tokens.save(OneTimeToken.issue(userId, SecureTokens.sha256(raw), purpose, now, ttl(purpose)));
        return new IssuedOneTimeToken(raw, saved.getExpiresAt());
    }

    /**
     * Consumes the token (atomic: two clicks on the same link, only one wins).
     * @return the user the token belongs to
     */
    @Transactional
    public UUID consume(String rawToken, TokenPurpose purpose) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidOneTimeTokenException();
        }
        Instant now = clock.instant();
        OneTimeToken token = tokens.findByTokenHash(SecureTokens.sha256(rawToken.trim()))
                .filter(found -> found.isUsable(purpose, now))
                .orElseThrow(InvalidOneTimeTokenException::new);
        if (tokens.markUsed(token.getId(), now) != 1) {
            throw new InvalidOneTimeTokenException();
        }
        return token.getUserId();
    }

    private Duration ttl(TokenPurpose purpose) {
        return switch (purpose) {
            case VERIFY_EMAIL -> properties.verifyEmailTtl();
            case RESET_PASSWORD -> properties.resetPasswordTtl();
            case ADMIN_INVITE -> properties.inviteTtl();
        };
    }
}
