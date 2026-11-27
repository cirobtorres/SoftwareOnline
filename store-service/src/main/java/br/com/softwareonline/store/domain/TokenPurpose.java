package br.com.softwareonline.store.domain;

/** Purpose of a single-use token (e-mail links). */
public enum TokenPurpose {
    VERIFY_EMAIL,
    RESET_PASSWORD,
    ADMIN_INVITE
}
