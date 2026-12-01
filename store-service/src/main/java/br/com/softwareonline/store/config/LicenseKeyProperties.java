package br.com.softwareonline.store.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Secrets of the license keys (SPEC §8.4). Both base64, generated with {@code openssl rand -base64 32}.
 *
 * @param encryptionKey     AES-256 key (exactly 32 bytes). Shared with the notification-service,
 *                          the only one that decrypts (to build the e-mail)
 * @param fingerprintSecret HMAC-SHA256 secret of the duplicate check (at least 32 bytes). Store only
 */
@ConfigurationProperties(prefix = "licenses")
public record LicenseKeyProperties(String encryptionKey, String fingerprintSecret) {
    @Override
    public String toString() {
        return "LicenseKeyProperties[***]";
    }
}
