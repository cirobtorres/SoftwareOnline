package br.com.softwareonline.store.domain;

import java.util.List;

/**
 * Admin roles (SPEC §5.1). SUPER_ADMIN is above ADMIN: it can do everything an ADMIN does, plus
 * what only it can (invite admins). There is a single SUPER_ADMIN, the one of BOOTSTRAP_ADMIN_*.
 */
public enum UserRole {
    ADMIN,
    SUPER_ADMIN;

    /** This role plus the ones it implies (JWT "roles" claim and Spring authorities). */
    public List<UserRole> granted() {
        return this == SUPER_ADMIN ? List.of(SUPER_ADMIN, ADMIN) : List.of(ADMIN);
    }
}
