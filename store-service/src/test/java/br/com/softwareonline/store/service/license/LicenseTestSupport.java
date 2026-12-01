package br.com.softwareonline.store.service.license;

import java.security.SecureRandom;
import java.util.Base64;

/** Throwaway secrets for the license key tests (same format as `openssl rand -base64 32`). */
public final class LicenseTestSupport {
    private LicenseTestSupport() {}

    public static String randomBase64Key() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    public static LicenseKeyCipher cipher() {
        return LicenseKeyCipher.fromBase64(randomBase64Key());
    }

    public static LicenseKeyFingerprinter fingerprinter() {
        return LicenseKeyFingerprinter.fromBase64(randomBase64Key());
    }
}
