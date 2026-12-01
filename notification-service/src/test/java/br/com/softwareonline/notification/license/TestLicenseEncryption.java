package br.com.softwareonline.notification.license;

import br.com.softwareonline.notification.event.OrderStatusChangedEvent;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

/** Encrypts like the store-service's LicenseKeyCipher, to build v2 events in the tests. */
public final class TestLicenseEncryption {
    private static final SecureRandom RANDOM = new SecureRandom();

    private TestLicenseEncryption() {}

    public static String randomBase64Key() {
        byte[] key = new byte[32];
        RANDOM.nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }

    public static OrderStatusChangedEvent.License license(String base64Key, String orderItemId, int unit, String plaintext) {
        try {
            String id = UUID.randomUUID().toString();
            byte[] nonce = new byte[12];
            RANDOM.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(Base64.getDecoder().decode(base64Key), "AES"),
                    new GCMParameterSpec(128, nonce));
            cipher.updateAAD(id.getBytes(StandardCharsets.UTF_8));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            Base64.Encoder b64 = Base64.getEncoder();
            return new OrderStatusChangedEvent.License(id, orderItemId, UUID.randomUUID().toString(), "AutoCAD", unit,
                    "AES-256-GCM", b64.encodeToString(ciphertext), b64.encodeToString(nonce));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
