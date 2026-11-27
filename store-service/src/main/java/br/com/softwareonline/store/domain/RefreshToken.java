package br.com.softwareonline.store.domain;

import jakarta.persistence.*;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * One refresh token of a family (one family = one sign-in on one device). Only the SHA-256 of
 * the token is stored. Revoked tokens stay until they expire: reuse detection needs them.
 * State changes go through atomic UPDATEs in RefreshTokenRepository, not through setters.
 */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "token_hash", nullable = false, updatable = false, length = 64)
    private String tokenHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "replaced_by")
    private UUID replacedBy;

    @Column(name = "user_agent", updatable = false, length = 512)
    private String userAgent;

    @Column(updatable = false, length = 45)
    private String ip;

    protected RefreshToken() {}

    public static RefreshToken issue(
            UUID userId, UUID familyId, String tokenHash, Instant now, Duration ttl, String userAgent, String ip) {
        RefreshToken token = new RefreshToken();
        token.userId = userId;
        token.familyId = familyId;
        token.tokenHash = tokenHash;
        token.createdAt = now;
        token.expiresAt = now.plus(ttl);
        token.userAgent = userAgent;
        token.ip = ip;
        return token;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isActive(Instant now) {
        return !isRevoked() && !isExpired(now);
    }

    public UUID getId() { return id; }
    public UUID getFamilyId() { return familyId; }
    public UUID getUserId() { return userId; }
    public String getTokenHash() { return tokenHash; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public UUID getReplacedBy() { return replacedBy; }
    public String getUserAgent() { return userAgent; }
    public String getIp() { return ip; }
}
