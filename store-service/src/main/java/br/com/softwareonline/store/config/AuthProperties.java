package br.com.softwareonline.store.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Admin authentication settings (SPEC §5 and §6). Times have the SPEC values as defaults.
 *
 * @param frontendUrl  base of the e-mail links (DOMAIN)
 * @param bffApiKey    shared with the web BFF: only with it the store trusts X-Forwarded-For (SPEC §6.4)
 * @param recoveryMinResponseTime "forgot password" and "resend verification" never answer faster than this,
 *                     so the response time does not tell whether the e-mail exists
 */
@ConfigurationProperties(prefix = "security.auth")
public record AuthProperties(
        Jwt jwt,
        Bootstrap bootstrap,
        String frontendUrl,
        String bffApiKey,
        @DefaultValue("15m") Duration accessTokenTtl,
        @DefaultValue("30d") Duration refreshTokenTtl,
        @DefaultValue("15s") Duration refreshReuseGrace,
        @DefaultValue("5") int maxFailedAttempts,
        @DefaultValue("15m") Duration lockDuration,
        @DefaultValue("15m") Duration verifyEmailTtl,
        @DefaultValue("15m") Duration resetPasswordTtl,
        @DefaultValue("48h") Duration inviteTtl,
        @DefaultValue("400ms") Duration recoveryMinResponseTime
) {
    /**
     * @param privateKey RSA private key: base64 of DER PKCS#8 (PEM text is accepted too)
     * @param publicKey  RSA public key: base64 of DER X.509/SPKI (same value used by the web)
     * @param keyId      "kid" of the JWT header
     */
    public record Jwt(String privateKey, String publicKey, String keyId, String issuer, String audience) {}

    /** First ADMIN, created only when none exists (SPEC §5.2). The password is never logged. */
    public record Bootstrap(String email, String password) {
        @Override
        public String toString() {
            return "Bootstrap[email=" + email + ", password=***]";
        }
    }
}
