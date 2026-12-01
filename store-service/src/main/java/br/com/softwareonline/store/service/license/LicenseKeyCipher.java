package br.com.softwareonline.store.service.license;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

/**
 * AES-256-GCM of the license keys (SPEC §8.4). Same format as notification-service's
 * LicenseKeyDecryptor:
 * - 12-byte random nonce, new for every key;
 * - ciphertext = encrypted bytes + 16-byte tag (Java's GCM output);
 * - AAD = the license key id, so a ciphertext copied to another row does not decrypt.
 * The store only ENCRYPTS in production code; {@link #decrypt} exists for the tests.
 */
public final class LicenseKeyCipher {
    public static final String ALGORITHM = "AES-256-GCM";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    public record Encrypted(byte[] ciphertext, byte[] nonce) {}

    private final SecretKey key;

    private LicenseKeyCipher(byte[] keyBytes) {
        this.key = new SecretKeySpec(keyBytes, "AES");
    }

    /** @param base64Key LICENSE_KEY_ENCRYPTION_KEY: exactly 32 bytes in base64 */
    public static LicenseKeyCipher fromBase64(String base64Key) {
        if (base64Key == null || base64Key.isBlank()) {
            throw new IllegalStateException("LICENSE_KEY_ENCRYPTION_KEY não definida (gere com: openssl rand -base64 32)");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64Key.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("LICENSE_KEY_ENCRYPTION_KEY não é base64 válido", e);
        }
        if (bytes.length != 32) {
            throw new IllegalStateException("LICENSE_KEY_ENCRYPTION_KEY precisa ter 32 bytes (tem " + bytes.length + ")");
        }
        return new LicenseKeyCipher(bytes);
    }

    public Encrypted encrypt(UUID licenseKeyId, String plaintext) {
        byte[] nonce = new byte[NONCE_BYTES];
        RANDOM.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(aad(licenseKeyId));
            return new Encrypted(cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8)), nonce);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar a chave de licença", e);
        }
    }

    /** @throws IllegalStateException wrong key, wrong id (AAD) or tampered data: GCM refuses */
    public String decrypt(UUID licenseKeyId, byte[] ciphertext, byte[] nonce) {
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(aad(licenseKeyId));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao decifrar a chave de licença " + licenseKeyId, e);
        }
    }

    private static byte[] aad(UUID licenseKeyId) {
        return licenseKeyId.toString().getBytes(StandardCharsets.UTF_8);
    }
}
