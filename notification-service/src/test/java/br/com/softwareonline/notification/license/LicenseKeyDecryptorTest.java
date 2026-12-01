package br.com.softwareonline.notification.license;

import br.com.softwareonline.notification.event.OrderStatusChangedEvent;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LicenseKeyDecryptorTest {

    final String key = TestLicenseEncryption.randomBase64Key();
    final LicenseKeyDecryptor decryptor = LicenseKeyDecryptor.fromBase64(key);

    @Test
    void decryptsWhatTheStoreEncrypts() {
        OrderStatusChangedEvent.License license = TestLicenseEncryption.license(key, "item-1", 1, "ABCD-EFGH-IJKL-1234");

        assertThat(decryptor.decrypt(license.licenseKeyId(), license.algorithm(), license.ciphertext(), license.nonce()))
                .isEqualTo("ABCD-EFGH-IJKL-1234");
    }

    @Test
    void refusesAnotherKeyAnotherIdTamperingAndUnknownAlgorithms() {
        OrderStatusChangedEvent.License license = TestLicenseEncryption.license(key, "item-1", 1, "ABCD-EFGH-IJKL-1234");

        LicenseKeyDecryptor other = LicenseKeyDecryptor.fromBase64(TestLicenseEncryption.randomBase64Key());
        assertThatThrownBy(() -> other.decrypt(license.licenseKeyId(), license.algorithm(), license.ciphertext(), license.nonce()))
                .isInstanceOf(LicenseDecryptionException.class)
                .hasMessageNotContaining("ABCD");

        // AAD: a ciphertext copied to another key id does not open
        assertThatThrownBy(() -> decryptor.decrypt(UUID.randomUUID().toString(), license.algorithm(), license.ciphertext(), license.nonce()))
                .isInstanceOf(LicenseDecryptionException.class);

        byte[] tampered = Base64.getDecoder().decode(license.ciphertext());
        tampered[0] ^= 1;
        assertThatThrownBy(() -> decryptor.decrypt(license.licenseKeyId(), license.algorithm(),
                Base64.getEncoder().encodeToString(tampered), license.nonce()))
                .isInstanceOf(LicenseDecryptionException.class);

        assertThatThrownBy(() -> decryptor.decrypt(license.licenseKeyId(), "AES-128-CBC", license.ciphertext(), license.nonce()))
                .isInstanceOf(LicenseDecryptionException.class);
        assertThatThrownBy(() -> decryptor.decrypt(license.licenseKeyId(), license.algorithm(), "@@@", license.nonce()))
                .isInstanceOf(LicenseDecryptionException.class);
    }

    @Test
    void theKeyMustBe32BytesOfBase64() {
        assertThatThrownBy(() -> LicenseKeyDecryptor.fromBase64("")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> LicenseKeyDecryptor.fromBase64("not base64!")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> LicenseKeyDecryptor.fromBase64(Base64.getEncoder().encodeToString(new byte[16])))
                .isInstanceOf(IllegalStateException.class);
    }
}
