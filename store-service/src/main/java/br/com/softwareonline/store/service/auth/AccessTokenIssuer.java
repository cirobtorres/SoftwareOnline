package br.com.softwareonline.store.service.auth;

import br.com.softwareonline.store.config.AuthProperties;
import br.com.softwareonline.store.domain.User;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Access token (SPEC §6.2): RS256 with kid; claims sub, roles, jti, iss, aud, iat, exp. No e-mail.
 * "roles" carries the implied roles too (SUPER_ADMIN -> ["SUPER_ADMIN", "ADMIN"]), so whoever only
 * checks for ADMIN (the web proxy) also lets the super user in.
 */
@Component
public class AccessTokenIssuer {

    public record IssuedAccessToken(String value, Instant issuedAt, Instant expiresAt) {}

    private final JwtEncoder encoder;
    private final AuthProperties properties;
    private final Clock clock;

    public AccessTokenIssuer(JwtEncoder encoder, AuthProperties properties, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    public IssuedAccessToken issue(User user) {
        return issue(user, clock.instant().truncatedTo(ChronoUnit.SECONDS));
    }

    /** {@code issuedAt} explicit: after a password change the new token is born at tokens_valid_after. */
    public IssuedAccessToken issue(User user, Instant issuedAt) {
        Instant expiresAt = issuedAt.plus(properties.accessTokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.jwt().issuer())
                .audience(List.of(properties.jwt().audience()))
                .subject(user.getId().toString())
                .id(UUID.randomUUID().toString())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("roles", user.getRole().granted().stream().map(Enum::name).toList())
                .build();

        JwsHeader.Builder header = JwsHeader.with(SignatureAlgorithm.RS256);
        String keyId = properties.jwt().keyId();
        if (keyId != null && !keyId.isBlank()) {
            header.keyId(keyId);
        }
        String value = encoder.encode(JwtEncoderParameters.from(header.build(), claims)).getTokenValue();
        return new IssuedAccessToken(value, issuedAt, expiresAt);
    }
}
