package br.com.softwareonline.store.service.license;

import br.com.softwareonline.store.domain.LicenseKey;
import br.com.softwareonline.store.domain.LicenseKeyStatus;
import br.com.softwareonline.store.domain.Product;
import br.com.softwareonline.store.dto.admin.LicenseKeyImportResponse;
import br.com.softwareonline.store.exception.ProductNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LicenseKeyImportDataJpaTest extends LicenseDataJpaTestBase {

    LicenseKeyImportService importer;
    Product autocad;
    final UUID admin = null; // created_by may be null (FK to users); the services pass the JWT subject

    @BeforeEach
    void setUp() {
        importer = new LicenseKeyImportService(keys, products, cipher, fingerprinter, clock);
        autocad = product("autocad");
    }

    @Test
    void reportsImportedDuplicatedAndInvalidWithTheLineNumbers() {
        String content = String.join("\n",
                "AAAAA-11111",      // 1 ok
                "",                 // 2 blank: ignored
                "BBBBB-22222",      // 3 ok
                "AAAAA-11111",      // 4 duplicate inside the batch
                "abc",              // 5 invalid (too short)
                "com espaço 123",   // 6 invalid (spaces)
                "CCCCC-33333\r");   // 7 ok (Windows line ending)

        LicenseKeyImportResponse result = importer.importKeys(autocad.getId(), content, admin);

        assertThat(result.imported()).isEqualTo(3);
        assertThat(result.duplicates()).isEqualTo(1);
        assertThat(result.invalid()).isEqualTo(2);
        assertThat(result.duplicateLines()).containsExactly(4);
        assertThat(result.invalidLines()).containsExactly(5, 6);
    }

    @Test
    void keysAreStoredEncryptedWithFingerprintAndLastFour() {
        importer.importKeys(autocad.getId(), "ZZZZZ-98765-4321", admin);
        em.clear();

        LicenseKey stored = keysOf(autocad).getFirst();
        assertThat(stored.getStatus()).isEqualTo(LicenseKeyStatus.AVAILABLE);
        assertThat(stored.getKeyLast4()).isEqualTo("4321");
        assertThat(stored.getKeyFingerprint()).isEqualTo(fingerprinter.fingerprint("ZZZZZ-98765-4321"));
        assertThat(new String(stored.getKeyCiphertext())).doesNotContain("ZZZZZ");
        assertThat(decrypt(stored)).isEqualTo("ZZZZZ-98765-4321");
    }

    @Test
    void keyAlreadyInStockIsADuplicateEvenIfRevoked() {
        importer.importKeys(autocad.getId(), "AAAAA-11111\nBBBBB-22222", admin);
        LicenseKey first = keysOf(autocad).stream().min(Comparator.comparing(LicenseKey::getKeyLast4)).orElseThrow();
        keys.revokeIfAvailable(first.getId(), clock.instant());

        LicenseKeyImportResponse again = importer.importKeys(autocad.getId(), "AAAAA-11111\nBBBBB-22222\nCCCCC-33333", admin);

        assertThat(again.imported()).isEqualTo(1);
        assertThat(again.duplicates()).isEqualTo(2);
        assertThat(again.duplicateLines()).containsExactly(1, 2);
    }

    @Test
    void sameKeyInAnotherProductIsNotADuplicate() {
        Product corel = product("coreldraw");
        importer.importKeys(autocad.getId(), "AAAAA-11111", admin);

        assertThat(importer.importKeys(corel.getId(), "AAAAA-11111", admin).imported()).isEqualTo(1);
    }

    @Test
    void readsCsvFirstColumnAndSkipsTheHeader() {
        String csv = "chave;observação\n\"AAAAA-11111\";lote 1\nBBBBB-22222,lote 2\n﻿CCCCC-33333";

        LicenseKeyImportResponse result = importer.importKeys(autocad.getId(), csv, admin);

        assertThat(result.imported()).isEqualTo(3);
        assertThat(result.invalid()).isZero();
        assertThat(keysOf(autocad)).extracting(LicenseKey::getKeyLast4).containsExactlyInAnyOrder("1111", "2222", "3333");
    }

    @Test
    void unknownOrDeletedProductIsNotFound() {
        Product deleted = product("excluido");
        deleted.softDelete();
        products.saveAndFlush(deleted);

        assertThatThrownBy(() -> importer.importKeys(UUID.randomUUID(), "AAAAA-11111", admin)).isInstanceOf(ProductNotFoundException.class);
        assertThatThrownBy(() -> importer.importKeys(deleted.getId(), "AAAAA-11111", admin)).isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void keyOfLineHandlesCsvQuotes() {
        assertThat(LicenseKeyImportService.keyOf("  \"AB,CD-1234\" , x")).isEqualTo("AB,CD-1234");
        assertThat(LicenseKeyImportService.keyOf("KEY-1234;resto")).isEqualTo("KEY-1234");
        assertThat(List.of(LicenseKeyImportService.keyOf("   "))).containsExactly("");
    }
}
