package br.com.softwareonline.store.service.license;

import br.com.softwareonline.store.domain.LicenseKey;
import br.com.softwareonline.store.dto.admin.LicenseKeyImportResponse;
import br.com.softwareonline.store.exception.LicenseImportConflictException;
import br.com.softwareonline.store.exception.LicenseImportTooLargeException;
import br.com.softwareonline.store.exception.ProductNotFoundException;
import br.com.softwareonline.store.repository.LicenseKeyRepository;
import br.com.softwareonline.store.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Batch import of license keys of one product (SPEC §8.4).
 *
 * Input: one key per line, or CSV (the key is the first column; a header "chave"/"key"/
 * "license_key" on line 1 is skipped). Each line is:
 * - invalid: not 5–200 printable ASCII characters without spaces;
 * - duplicate: same key already in the batch, or already in the product's stock in ANY status
 *   (found by fingerprint, without decrypting anything);
 * - imported: encrypted (AES-256-GCM, AAD = new id) and stored AVAILABLE.
 * Keys are never logged; the answer carries only counters and line numbers.
 */
@Service
public class LicenseKeyImportService {
    private static final Logger log = LoggerFactory.getLogger(LicenseKeyImportService.class);

    public static final int MAX_LINES = 10_000;
    static final int MAX_REPORTED_LINES = 50;
    private static final Pattern KEY = Pattern.compile("^[\\x21-\\x7E]{5,200}$");
    private static final Set<String> HEADERS = Set.of("chave", "key", "license_key", "licensekey", "license", "licenca", "licença");
    private static final int LOOKUP_CHUNK = 500;

    private final LicenseKeyRepository keys;
    private final ProductRepository products;
    private final LicenseKeyCipher cipher;
    private final LicenseKeyFingerprinter fingerprinter;
    private final Clock clock;

    public LicenseKeyImportService(
            LicenseKeyRepository keys,
            ProductRepository products,
            LicenseKeyCipher cipher,
            LicenseKeyFingerprinter fingerprinter,
            Clock clock
    ) {
        this.keys = keys;
        this.products = products;
        this.cipher = cipher;
        this.fingerprinter = fingerprinter;
        this.clock = clock;
    }

    /** @param importedBy admin id (license_keys.created_by) */
    @Transactional
    public LicenseKeyImportResponse importKeys(UUID productId, String content, UUID importedBy) {
        products.findByIdAndDeletedAtIsNull(productId).orElseThrow(() -> new ProductNotFoundException(productId.toString()));

        String[] lines = (content == null ? "" : content).split("\\r?\\n", -1);
        if (lines.length > MAX_LINES + 1) {
            throw new LicenseImportTooLargeException(MAX_LINES);
        }

        List<Integer> invalidLines = new ArrayList<>();
        List<Integer> duplicateLines = new ArrayList<>();
        int invalid = 0;
        int duplicates = 0;
        // fingerprint -> (line number, key), in input order, without repetitions inside the batch
        Map<String, Candidate> candidates = new LinkedHashMap<>();

        for (int i = 0; i < lines.length; i++) {
            int lineNumber = i + 1;
            String value = keyOf(lines[i]);
            if (value.isEmpty() || (lineNumber == 1 && HEADERS.contains(value.toLowerCase(Locale.ROOT)))) {
                continue; // blank line or CSV header
            }
            if (!KEY.matcher(value).matches()) {
                invalid++;
                report(invalidLines, lineNumber);
                continue;
            }
            String fingerprint = fingerprinter.fingerprint(value);
            if (candidates.containsKey(fingerprint)) {
                duplicates++;
                report(duplicateLines, lineNumber);
                continue;
            }
            candidates.put(fingerprint, new Candidate(lineNumber, value));
        }

        Set<String> existing = existingFingerprints(productId, candidates.keySet());
        Instant now = clock.instant();
        List<LicenseKey> fresh = new ArrayList<>();
        for (Map.Entry<String, Candidate> entry : candidates.entrySet()) {
            Candidate candidate = entry.getValue();
            if (existing.contains(entry.getKey())) {
                duplicates++;
                report(duplicateLines, candidate.line());
                continue;
            }
            UUID id = UUID.randomUUID();
            LicenseKeyCipher.Encrypted encrypted = cipher.encrypt(id, candidate.key());
            fresh.add(LicenseKey.available(id, productId, encrypted.ciphertext(), encrypted.nonce(),
                    entry.getKey(), last4(candidate.key()), importedBy, now));
        }

        try {
            keys.saveAllAndFlush(fresh);
        } catch (DataIntegrityViolationException e) {
            // Another import of the same keys committed between the lookup and this insert
            throw new LicenseImportConflictException();
        }

        duplicateLines.sort(null);
        log.info("License keys imported: product={} by={} imported={} duplicates={} invalid={}",
                productId, importedBy, fresh.size(), duplicates, invalid);
        return new LicenseKeyImportResponse(fresh.size(), duplicates, invalid, duplicateLines, invalidLines, 0);
    }

    private record Candidate(int line, String key) {}

    /** The key of a line: the whole line, or the first CSV column (comma or semicolon), without quotes. */
    static String keyOf(String line) {
        String value = line.strip();
        if (value.startsWith("﻿")) {
            value = value.substring(1); // BOM of files saved by Excel
        }
        int comma = indexOfSeparator(value);
        if (comma >= 0) {
            value = value.substring(0, comma).strip();
        }
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1).replace("\"\"", "\"").strip();
        }
        return value;
    }

    private static int indexOfSeparator(String value) {
        boolean quoted = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"') quoted = !quoted;
            if (!quoted && (c == ',' || c == ';')) return i;
        }
        return -1;
    }

    static String last4(String key) {
        return key.substring(key.length() - 4);
    }

    private Set<String> existingFingerprints(UUID productId, Set<String> fingerprints) {
        Set<String> existing = new HashSet<>();
        List<String> all = new ArrayList<>(fingerprints);
        for (int start = 0; start < all.size(); start += LOOKUP_CHUNK) {
            existing.addAll(keys.findExistingFingerprints(productId, all.subList(start, Math.min(all.size(), start + LOOKUP_CHUNK))));
        }
        return existing;
    }

    private static void report(List<Integer> lines, int line) {
        if (lines.size() < MAX_REPORTED_LINES) {
            lines.add(line);
        }
    }
}
