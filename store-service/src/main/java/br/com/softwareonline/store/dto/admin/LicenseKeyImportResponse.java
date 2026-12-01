package br.com.softwareonline.store.dto.admin;

import java.util.List;

/**
 * "X importadas, Y duplicadas, Z inválidas". Line numbers (1-based, at most 50 of each) point the
 * admin to the problems without sending any key back.
 */
public record LicenseKeyImportResponse(
        int imported,
        int duplicates,
        int invalid,
        List<Integer> duplicateLines,
        List<Integer> invalidLines,
        int ordersFulfilled
) {}
