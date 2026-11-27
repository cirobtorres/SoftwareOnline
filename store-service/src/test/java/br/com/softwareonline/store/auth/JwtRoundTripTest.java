package br.com.softwareonline.store.auth;

import br.com.softwareonline.store.config.AuthProperties;
import br.com.softwareonline.store.config.RsaKeys;
import br.com.softwareonline.store.config.security.ExpiryValidator;
import br.com.softwareonline.store.config.security.JwtConfiguration;
import br.com.softwareonline.store.domain.User;
import br.com.softwareonline.store.service.auth.AccessTokenIssuer;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.KeyPair;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** RS256 sign + validate with keys in the SPEC format (base64 of DER). */
class JwtRoundTripTest {

    final KeyPair keys = AuthTestSupport.rsaKeyPair();
    final AuthProperties properties = AuthTestSupport.properties(keys);
    final AuthTestSupport.MutableClock clock = new AuthTestSupport.MutableClock(Instant.parse("2026-11-24T12:00:00Z"));

    final AccessTokenIssuer issuer = new AccessTokenIssuer(
            JwtConfiguration.encoder(RsaKeys.publicKey(properties.jwt().publicKey()), RsaKeys.privateKey(properties.jwt().privateKey()), "test-kid"),
            properties, clock);

    private JwtDecoder decoder(String audience) {
        return JwtConfiguration.decoder(RsaKeys.publicKey(properties.jwt().publicKey()), AuthTestSupport.ISSUER, audience, clock);
    }

    private static User admin() {
        User user = User.verifiedAdmin("admin@exemplo.com", "hash", Instant.EPOCH);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }

    @Test
    void issuesTheClaimsOfTheSpecAndValidates() {
        User user = admin();
        String token = issuer.issue(user).value();

        Jwt jwt = decoder(AuthTestSupport.AUDIENCE).decode(token);
        assertThat(jwt.getSubject()).isEqualTo(user.getId().toString());
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("ADMIN");
        assertThat(jwt.getId()).isNotBlank();
        assertThat(jwt.getHeaders()).containsEntry("kid", "test-kid");
        assertThat(jwt.getExpiresAt()).isEqualTo(jwt.getIssuedAt().plus(Duration.ofMinutes(15)));
        assertThat(jwt.getClaims()).doesNotContainKey("email");
    }

    @Test
    void superUserCarriesTheImpliedAdminRole() {
        User root = User.superAdmin("root@exemplo.com", "hash", Instant.EPOCH);
        ReflectionTestUtils.setField(root, "id", UUID.randomUUID());

        Jwt jwt = decoder(AuthTestSupport.AUDIENCE).decode(issuer.issue(root).value());
        // The web proxy only checks for ADMIN: the super user must carry it too
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("SUPER_ADMIN", "ADMIN");
    }

    @Test
    void expiredTokenFailsOnlyWithTheExpiredMarker() {
        String token = issuer.issue(admin()).value();
        clock.advance(Duration.ofMinutes(16));

        assertThatThrownBy(() -> decoder(AuthTestSupport.AUDIENCE).decode(token))
                .isInstanceOf(JwtValidationException.class)
                .satisfies(e -> assertThat(((JwtValidationException) e).getErrors())
                        .allMatch(error -> ExpiryValidator.EXPIRED.equals(error.getDescription())));
    }

    @Test
    void wrongAudienceIsRejected() {
        String token = issuer.issue(admin()).value();
        assertThatThrownBy(() -> decoder("outro-publico").decode(token)).isInstanceOf(JwtValidationException.class);
    }

    @Test
    void keysAlsoAcceptPemText() {
        String pem = "-----BEGIN PUBLIC KEY-----\n" + AuthTestSupport.base64(keys.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----\n";
        assertThat(RsaKeys.publicKey(pem).getModulus()).isEqualTo(RsaKeys.publicKey(properties.jwt().publicKey()).getModulus());
    }
}
