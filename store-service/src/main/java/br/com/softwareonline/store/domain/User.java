package br.com.softwareonline.store.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/**
 * Admin user. There is no public sign-up: admins are invited by the SUPER_ADMIN, and the
 * SUPER_ADMIN is created by the bootstrap seed (SPEC §5.2). "users" (plural) because USER is a
 * reserved word in SQL.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 254)
    private String email;

    // BCrypt; null = no usable password yet (pending invite)
    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "tokens_valid_after", nullable = false)
    private Instant tokensValidAfter;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected User() {}

    /** trim + lower case. Every lookup and every write goes through this. */
    public static String normalizeEmail(String raw) {
        return raw == null ? null : raw.trim().toLowerCase(Locale.ROOT);
    }

    /** Invited admin: enabled, no usable password, e-mail not verified (the invite verifies it). */
    public static User invited(String email, Instant now) {
        User user = new User();
        user.email = normalizeEmail(email);
        user.role = UserRole.ADMIN;
        user.enabled = true;
        user.tokensValidAfter = now;
        return user;
    }

    /** ADMIN with password and verified e-mail (an invite already accepted). */
    public static User verifiedAdmin(String email, String passwordHash, Instant now) {
        User user = invited(email, now);
        user.passwordHash = passwordHash;
        user.emailVerifiedAt = now;
        return user;
    }

    /** The super user of BOOTSTRAP_ADMIN_* (SPEC §5.2): verified, role SUPER_ADMIN. */
    public static User superAdmin(String email, String passwordHash, Instant now) {
        User user = verifiedAdmin(email, passwordHash, now);
        user.role = UserRole.SUPER_ADMIN;
        return user;
    }

    /** An existing admin named in BOOTSTRAP_ADMIN_EMAIL becomes the super user. Password untouched. */
    public void promoteToSuperAdmin() {
        this.role = UserRole.SUPER_ADMIN;
    }

    public boolean isSuperAdmin() {
        return role == UserRole.SUPER_ADMIN;
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    public boolean hasPassword() {
        return passwordHash != null;
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    public void loginSucceeded(Instant now) {
        this.failedAttempts = 0;
        this.lockedUntil = null;
        this.lastLoginAt = now;
    }

    /**
     * New password (change, reset or invite acceptance). Also unlocks the account and moves
     * tokensValidAfter: every access token issued before it stops working.
     */
    public void setPassword(String passwordHash, Instant tokensValidAfter) {
        this.passwordHash = passwordHash;
        this.failedAttempts = 0;
        this.lockedUntil = null;
        revokeTokensIssuedBefore(tokensValidAfter);
    }

    public void revokeTokensIssuedBefore(Instant instant) {
        if (tokensValidAfter == null || instant.isAfter(tokensValidAfter)) {
            this.tokensValidAfter = instant;
        }
    }

    public void markEmailVerified(Instant now) {
        if (emailVerifiedAt == null) {
            this.emailVerifiedAt = now;
        }
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public UserRole getRole() { return role; }
    public boolean isEnabled() { return enabled; }
    public Instant getEmailVerifiedAt() { return emailVerifiedAt; }
    public int getFailedAttempts() { return failedAttempts; }
    public Instant getLockedUntil() { return lockedUntil; }
    public Instant getLastLoginAt() { return lastLoginAt; }
    public Instant getTokensValidAfter() { return tokensValidAfter; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
