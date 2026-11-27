package br.com.softwareonline.store.auth;

import br.com.softwareonline.store.config.AuthProperties;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Base64;

/** Shared fixtures of the auth tests: RSA keys in the SPEC format, properties, a movable clock. */
public final class AuthTestSupport {
    public static final String ISSUER = "softwareonline-store";
    public static final String AUDIENCE = "softwareonline-admin";

    private AuthTestSupport() {}

    public static KeyPair rsaKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** base64 of DER, as in secrets/JWT_PRIVATE_KEY and secrets/JWT_PUBLIC_KEY. */
    public static String base64(byte[] der) {
        return Base64.getEncoder().encodeToString(der);
    }

    public static AuthProperties properties(KeyPair keys) {
        return new AuthProperties(
                new AuthProperties.Jwt(base64(keys.getPrivate().getEncoded()), base64(keys.getPublic().getEncoded()), "test-kid", ISSUER, AUDIENCE),
                new AuthProperties.Bootstrap(null, null),
                "http://localhost:3000",
                "bff-key",
                Duration.ofMinutes(15),
                Duration.ofDays(30),
                Duration.ofSeconds(15),
                5,
                Duration.ofMinutes(15),
                Duration.ofMinutes(15),
                Duration.ofMinutes(15),
                Duration.ofHours(48),
                Duration.ZERO);
    }

    public static AuthProperties properties() {
        return new AuthProperties(
                new AuthProperties.Jwt(null, null, "test-kid", ISSUER, AUDIENCE),
                new AuthProperties.Bootstrap(null, null),
                "http://localhost:3000",
                "bff-key",
                Duration.ofMinutes(15),
                Duration.ofDays(30),
                Duration.ofSeconds(15),
                5,
                Duration.ofMinutes(15),
                Duration.ofMinutes(15),
                Duration.ofMinutes(15),
                Duration.ofHours(48),
                Duration.ZERO);
    }

    /** Clock the test can move forward. */
    public static final class MutableClock extends Clock {
        private Instant now;

        public MutableClock(Instant start) {
            this.now = start;
        }

        public void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
