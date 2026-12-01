package br.com.softwareonline.store.service.license;

import br.com.softwareonline.store.dto.admin.AdminLicenseKeyResponse;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** AES-256-GCM, HMAC fingerprint and masking (SPEC §8.4). */
class LicenseKeyCryptoTest {

    final LicenseKeyCipher cipher = LicenseTestSupport.cipher();
    final UUID id = UUID.randomUUID();

    @Test
    void encryptsAndDecryptsBack() {
        LicenseKeyCipher.Encrypted encrypted = cipher.encrypt(id, "ABCDE-12345-FGHIJ-67890");

        assertThat(encrypted.nonce()).hasSize(12);
        assertThat(new String(encrypted.ciphertext(), StandardCharsets.UTF_8)).doesNotContain("ABCDE");
        assertThat(cipher.decrypt(id, encrypted.ciphertext(), encrypted.nonce())).isEqualTo("ABCDE-12345-FGHIJ-67890");
    }

    @Test
    void everyEncryptionHasItsOwnNonce() {
        LicenseKeyCipher.Encrypted first = cipher.encrypt(id, "SAME-KEY-0001");
        LicenseKeyCipher.Encrypted second = cipher.encrypt(id, "SAME-KEY-0001");

        assertThat(first.nonce()).isNotEqualTo(second.nonce());
        assertThat(first.ciphertext()).isNotEqualTo(second.ciphertext());
    }

    @Test
    void refusesOtherIdOtherKeyAndTamperedData() {
        LicenseKeyCipher.Encrypted encrypted = cipher.encrypt(id, "ABCDE-12345");

        // AAD = id: a ciphertext copied to another row does not decrypt
        assertThatThrownBy(() -> cipher.decrypt(UUID.randomUUID(), encrypted.ciphertext(), encrypted.nonce()))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> LicenseTestSupport.cipher().decrypt(id, encrypted.ciphertext(), encrypted.nonce()))
                .isInstanceOf(IllegalStateException.class);

        byte[] tampered = encrypted.ciphertext().clone();
        tampered[0] ^= 1;
        assertThatThrownBy(() -> cipher.decrypt(id, tampered, encrypted.nonce())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void keyMustBe32BytesOfBase64() {
        assertThatThrownBy(() -> LicenseKeyCipher.fromBase64(null)).hasMessageContaining("LICENSE_KEY_ENCRYPTION_KEY");
        assertThatThrownBy(() -> LicenseKeyCipher.fromBase64(Base64.getEncoder().encodeToString(new byte[16])))
                .hasMessageContaining("32 bytes");
        assertThatThrownBy(() -> LicenseKeyCipher.fromBase64("não é base64!")).hasMessageContaining("base64");
        assertThatThrownBy(() -> LicenseKeyFingerprinter.fromBase64(Base64.getEncoder().encodeToString(new byte[8])))
                .hasMessageContaining("32 bytes");
    }

    @Test
    void fingerprintIsDeterministicAndDependsOnTheSecret() {
        LicenseKeyFingerprinter fingerprinter = LicenseTestSupport.fingerprinter();

        assertThat(fingerprinter.fingerprint("ABCDE-12345")).isEqualTo(fingerprinter.fingerprint("ABCDE-12345")).hasSize(64);
        assertThat(fingerprinter.fingerprint("ABCDE-12345")).isNotEqualTo(fingerprinter.fingerprint("ABCDE-12346"));
        assertThat(LicenseTestSupport.fingerprinter().fingerprint("ABCDE-12345")).isNotEqualTo(fingerprinter.fingerprint("ABCDE-12345"));
    }

    @Test
    void maskShowsOnlyTheLastFourCharacters() {
        assertThat(AdminLicenseKeyResponse.mask("6789")).isEqualTo("••••6789");
        assertThat(LicenseKeyImportService.last4("ABCDE-12345-6789")).isEqualTo("6789");
    }
}
