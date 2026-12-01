package br.com.softwareonline.store.domain;

/**
 * AVAILABLE -> RESERVED (payment confirmed, allocated to one unit) -> DELIVERED (e-mail sent).
 * AVAILABLE -> REVOKED (admin). Allocated keys are never revoked here (outside Phase 4).
 */
public enum LicenseKeyStatus {
    AVAILABLE,
    RESERVED,
    DELIVERED,
    REVOKED
}
