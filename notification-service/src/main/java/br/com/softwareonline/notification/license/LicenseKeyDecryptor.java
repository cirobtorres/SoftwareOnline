package br.com.softwareonline.notification.license;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.UUID;

/**
 * Decrypts the license keys of the OrderStatusChangedEvent v2 (SPEC §8.4). Same format as the
 * store-service's LicenseKeyCipher:
 * - AES/GCM/NoPadding, 256-bit key (LICENSE_KEY_ENCRYPTION_KEY);
 * - 12-byte nonce, 128-bit tag appended to the ciphertext;
 * - AAD = license key id (UUID, canonical lowercase text, UTF-8);
 * - ciphertext and nonce in base64 in the event.
 * The plain key only exists in memory while the e-mail is built. Never log it.
 */
public final class LicenseKeyDecryptor {
    public static final String ALGORITHM = "AES-256-GCM";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKey key;

    private LicenseKeyDecryptor(byte[] keyBytes) {
        this.key = new SecretKeySpec(keyBytes, "AES");
    }

    /** @param base64Key exactly 32 bytes in base64 */
    public static LicenseKeyDecryptor fromBase64(String base64Key) {
        if (base64Key == null || base64Key.isBlank()) {
            throw new IllegalStateException("LICENSE_KEY_ENCRYPTION_KEY não definida (use a mesma do store-service)");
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
        return new LicenseKeyDecryptor(bytes);
    }

    /**
     * @throws LicenseDecryptionException unknown algorithm, bad base64, wrong key, wrong id or
     *                                    tampered data. The message never carries key material
     */
    public String decrypt(String licenseKeyId, String algorithm, String ciphertextBase64, String nonceBase64) {
        if (!ALGORITHM.equals(algorithm)) {
            throw new LicenseDecryptionException("Algoritmo não suportado na chave " + licenseKeyId + ": " + algorithm, null);
        }
        try {
            UUID id = UUID.fromString(licenseKeyId);
            byte[] nonce = Base64.getDecoder().decode(nonceBase64);
            byte[] ciphertext = Base64.getDecoder().decode(ciphertextBase64);
            if (nonce.length != NONCE_BYTES) {
                throw new LicenseDecryptionException("Nonce inválido na chave " + licenseKeyId, null);
            }
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(id.toString().getBytes(StandardCharsets.UTF_8));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new LicenseDecryptionException("Dados inválidos na chave " + licenseKeyId, null);
        } catch (GeneralSecurityException e) {
            // Do not chain the cause: some providers put buffer details in it
            throw new LicenseDecryptionException("Falha ao decifrar a chave " + licenseKeyId
                    + " (LICENSE_KEY_ENCRYPTION_KEY diferente da do store ou dado adulterado)", null);
        }
    }
}
