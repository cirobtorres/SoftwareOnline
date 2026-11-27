package br.com.softwareonline.store.service.auth;

import br.com.softwareonline.store.config.AuthProperties;
import br.com.softwareonline.store.domain.RefreshToken;
import br.com.softwareonline.store.exception.RefreshReuseDetectedException;
import br.com.softwareonline.store.exception.RefreshTokenInvalidException;
import br.com.softwareonline.store.repository.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Refresh tokens and their rotation (SPEC §6.3).
 *
 * Every use revokes the presented token with an atomic UPDATE (only one request wins) and
 * creates its successor in the same family. If a token that was JUST rotated comes back inside
 * the tolerance window (parallel requests, several tabs), the caller gets the successor without
 * alarm. Outside the window, it is a replay: the whole family is revoked (REFRESH_REUSE_DETECTED).
 *
 * Returning "the successor" needs its raw value, which the database does not have (hash only).
 * It is kept in memory for the window, in the instance that rotated it. If the replay reaches
 * ANOTHER instance, that instance gives the caller a new token of the same family (a sibling)
 * instead: same outcome for the user, no alarm. Known limitation, documented in the SPEC.
 */
@Service
public class RefreshTokenService {
    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

    /** Raw refresh token + its row. */
    public record IssuedRefreshToken(String value, RefreshToken token) {}

    private record RecentSuccessor(UUID successorId, IssuedRefreshToken successor, Instant until) {}

    private final RefreshTokenRepository tokens;
    private final AuthProperties properties;
    private final Clock clock;
    private final Map<UUID, RecentSuccessor> recentSuccessors = new ConcurrentHashMap<>();

    public RefreshTokenService(RefreshTokenRepository tokens, AuthProperties properties, Clock clock) {
        this.tokens = tokens;
        this.properties = properties;
        this.clock = clock;
    }

    /** New sign-in = new family. */
    @Transactional
    public IssuedRefreshToken startFamily(UUID userId, ClientInfo client) {
        return create(userId, UUID.randomUUID(), client, clock.instant());
    }

    /**
     * @return the token the caller must use from now on
     * @throws RefreshTokenInvalidException  unknown, expired, revoked (sign-out) or session no longer valid
     * @throws RefreshReuseDetectedException rotated token replayed outside the window (family revoked)
     */
    @Transactional(noRollbackFor = {RefreshReuseDetectedException.class, RefreshTokenInvalidException.class})
    public IssuedRefreshToken rotate(String rawToken, ClientInfo client) {
        Instant now = clock.instant();
        RefreshToken current = tokens.findByTokenHash(SecureTokens.sha256(rawToken))
                .orElseThrow(RefreshTokenInvalidException::new);
        if (current.isExpired(now)) {
            throw new RefreshTokenInvalidException();
        }

        if (!current.isRevoked()) {
            if (tokens.revokeIfActive(current.getId(), now) == 1) {
                IssuedRefreshToken successor = create(current.getUserId(), current.getFamilyId(), client, now);
                tokens.linkSuccessor(current.getId(), successor.token().getId());
                rememberAfterCommit(current.getId(), successor, now);
                return successor;
            }
            // Lost the race: another request rotated it a moment ago. Re-read what it wrote
            current = tokens.findById(current.getId()).orElseThrow(RefreshTokenInvalidException::new);
        }

        return replay(current, client, now);
    }

    private IssuedRefreshToken replay(RefreshToken current, ClientInfo client, Instant now) {
        if (current.getReplacedBy() == null) {
            // Revoked by sign-out / password change, not by rotation: just invalid
            throw new RefreshTokenInvalidException();
        }

        boolean insideWindow = current.getRevokedAt().plus(properties.refreshReuseGrace()).isAfter(now);
        if (!insideWindow) {
            int revoked = tokens.revokeFamily(current.getFamilyId(), now);
            log.warn("Refresh token reuse detected: family={} user={} revoked={} ip={}",
                    current.getFamilyId(), current.getUserId(), revoked, client.ip());
            throw new RefreshReuseDetectedException();
        }

        // Inside the window the successor must still be alive (not signed out in the meantime)
        RefreshToken successor = tokens.findById(current.getReplacedBy()).orElse(null);
        if (successor == null || !successor.isActive(now)) {
            throw new RefreshTokenInvalidException();
        }

        RecentSuccessor recent = recentSuccessors.get(current.getId());
        if (recent != null && recent.until().isAfter(now) && recent.successorId().equals(successor.getId())) {
            return recent.successor();
        }
        // Rotated by another instance: a sibling in the same family
        return create(current.getUserId(), current.getFamilyId(), client, now);
    }

    /** Sign-out of one device: the presented token's whole family. Unknown token = nothing to do. */
    @Transactional
    public void revokeFamilyOf(String rawToken) {
        tokens.findByTokenHash(SecureTokens.sha256(rawToken))
                .ifPresent(token -> tokens.revokeFamily(token.getFamilyId(), clock.instant()));
    }

    @Transactional
    public void revokeFamily(UUID familyId) {
        tokens.revokeFamily(familyId, clock.instant());
    }

    /** Password change/reset, sign out everywhere. */
    @Transactional
    public void revokeAllOfUser(UUID userId) {
        tokens.revokeAllOfUser(userId, clock.instant());
    }

    private IssuedRefreshToken create(UUID userId, UUID familyId, ClientInfo client, Instant now) {
        String raw = SecureTokens.newToken();
        // saveAndFlush: the bulk UPDATEs of this repository clear the persistence context, and an
        // insert still pending at that moment would be lost
        RefreshToken saved = tokens.saveAndFlush(RefreshToken.issue(
                userId, familyId, SecureTokens.sha256(raw), now, properties.refreshTokenTtl(), client.userAgent(), client.ip()));
        return new IssuedRefreshToken(raw, saved);
    }

    // Only after commit: a rolled-back rotation must never be handed out
    private void rememberAfterCommit(UUID predecessorId, IssuedRefreshToken successor, Instant now) {
        RecentSuccessor recent = new RecentSuccessor(successor.token().getId(), successor, now.plus(properties.refreshReuseGrace()));
        Runnable remember = () -> {
            recentSuccessors.values().removeIf(entry -> !entry.until().isAfter(clock.instant()));
            recentSuccessors.put(predecessorId, recent);
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    remember.run();
                }
            });
        } else {
            remember.run();
        }
    }
}
