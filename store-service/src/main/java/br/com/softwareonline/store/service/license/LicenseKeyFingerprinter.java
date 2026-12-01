package br.com.softwareonline.store.service.license;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.HexFormat;

/**
 * HMAC-SHA256 of the license key (SPEC §8.4): equal keys give equal fingerprints, so
 * duplicates are found (unique per product) without decrypting anything. With its own secret,
 * a leaked database does not allow testing guessed keys against the fingerprints.
 */
public final class LicenseKeyFingerprinter {
    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec secret;

    private LicenseKeyFingerprinter(byte[] secret) {
        this.secret = new SecretKeySpec(secret, ALGORITHM);
    }

    /** @param base64Secret LICENSE_KEY_FINGERPRINT_SECRET: at least 32 bytes in base64 */
    public static LicenseKeyFingerprinter fromBase64(String base64Secret) {
        if (base64Secret == null || base64Secret.isBlank()) {
            throw new IllegalStateException("LICENSE_KEY_FINGERPRINT_SECRET não definida (gere com: openssl rand -base64 32)");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64Secret.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("LICENSE_KEY_FINGERPRINT_SECRET não é base64 válido", e);
        }
        if (bytes.length < 32) {
            throw new IllegalStateException("LICENSE_KEY_FINGERPRINT_SECRET precisa ter pelo menos 32 bytes (tem " + bytes.length + ")");
        }
        return new LicenseKeyFingerprinter(bytes);
    }

    /** Lower-case hex, 64 characters. */
    public String fingerprint(String licenseKey) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(secret);
            return HexFormat.of().formatHex(mac.doFinal(licenseKey.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
