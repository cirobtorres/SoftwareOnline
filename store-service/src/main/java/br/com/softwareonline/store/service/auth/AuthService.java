package br.com.softwareonline.store.service.auth;

import br.com.softwareonline.store.config.AuthProperties;
import br.com.softwareonline.store.domain.TokenPurpose;
import br.com.softwareonline.store.domain.User;
import br.com.softwareonline.store.dto.auth.MeResponse;
import br.com.softwareonline.store.dto.auth.TokenResponse;
import br.com.softwareonline.store.event.AuthEmailEvent;
import br.com.softwareonline.store.exception.InvalidCredentialsException;
import br.com.softwareonline.store.exception.InvalidCurrentPasswordException;
import br.com.softwareonline.store.exception.InvalidOneTimeTokenException;
import br.com.softwareonline.store.exception.RefreshReuseDetectedException;
import br.com.softwareonline.store.exception.RefreshTokenInvalidException;
import br.com.softwareonline.store.exception.UserNotFoundException;
import br.com.softwareonline.store.repository.UserRepository;
import br.com.softwareonline.store.service.auth.ratelimit.RateLimitRule;
import br.com.softwareonline.store.service.auth.ratelimit.RateLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Admin authentication (SPEC §6). Messages to the user are generic on purpose. */
@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenIssuer accessTokens;
    private final RefreshTokenService refreshTokens;
    private final OneTimeTokenService oneTimeTokens;
    private final RateLimiter rateLimiter;
    private final ApplicationEventPublisher events;
    private final AuthLinks links;
    private final AuthProperties properties;
    private final Clock clock;
    // Compared when the e-mail does not exist, so both paths cost one BCrypt check (timing)
    private final String dummyHash;

    public AuthService(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            AccessTokenIssuer accessTokens,
            RefreshTokenService refreshTokens,
            OneTimeTokenService oneTimeTokens,
            RateLimiter rateLimiter,
            ApplicationEventPublisher events,
            AuthLinks links,
            AuthProperties properties,
            Clock clock
    ) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.oneTimeTokens = oneTimeTokens;
        this.rateLimiter = rateLimiter;
        this.events = events;
        this.links = links;
        this.properties = properties;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * Every failure answers the same InvalidCredentialsException. A wrong password counts toward the
     * lock (5 -> 15 min); the count is committed even though the method throws.
     */
    @Transactional(noRollbackFor = InvalidCredentialsException.class)
    public TokenResponse login(String rawEmail, String password, ClientInfo client) {
        String email = User.normalizeEmail(rawEmail);
        rateLimiter.consume(RateLimitRule.LOGIN_BY_IP, client.ip());
        rateLimiter.consume(RateLimitRule.LOGIN_BY_EMAIL, email);

        Instant now = clock.instant();
        User user = users.findByEmail(email).orElse(null);
        boolean hasPassword = user != null && user.hasPassword();
        boolean matches = passwordEncoder.matches(password == null ? "" : password, hasPassword ? user.getPasswordHash() : dummyHash);

        if (!hasPassword || !user.isEnabled() || user.isLocked(now)) {
            throw new InvalidCredentialsException();
        }
        if (!matches) {
            users.registerFailedLogin(user.getId(), properties.maxFailedAttempts(), now.plus(properties.lockDuration()), now);
            throw new InvalidCredentialsException();
        }
        if (!user.isEmailVerified()) {
            throw new InvalidCredentialsException();
        }

        user.loginSucceeded(now);
        users.save(user);
        return newSession(user, client, null);
    }

    @Transactional(noRollbackFor = {RefreshReuseDetectedException.class, RefreshTokenInvalidException.class})
    public TokenResponse refresh(String rawRefreshToken, ClientInfo client) {
        RefreshTokenService.IssuedRefreshToken refresh = refreshTokens.rotate(rawRefreshToken, client);
        User user = users.findById(refresh.token().getUserId()).orElse(null);
        if (user == null || !user.isEnabled()) {
            refreshTokens.revokeFamily(refresh.token().getFamilyId());
            throw new RefreshTokenInvalidException();
        }
        return response(accessTokens.issue(user), refresh);
    }

    /** Sign out of this device (its refresh token family). Always succeeds. */
    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokens.revokeFamilyOf(rawRefreshToken);
        }
    }

    /** Sign out everywhere: every refresh token + every access token issued until now. */
    @Transactional
    public void logoutAll(UUID userId) {
        User user = users.findById(userId).orElseThrow(UserNotFoundException::new);
        user.revokeTokensIssuedBefore(nextSecond());
        users.save(user);
        refreshTokens.revokeAllOfUser(userId);
    }

    @Transactional(readOnly = true)
    public MeResponse me(UUID userId) {
        return users.findById(userId).map(MeResponse::from).orElseThrow(UserNotFoundException::new);
    }

    /**
     * Revokes every session of the user (other devices fall) and returns a NEW pair for the
     * current one, issued at tokens_valid_after so it passes the revocation check.
     */
    @Transactional
    public TokenResponse changePassword(UUID userId, String currentPassword, String newPassword, ClientInfo client) {
        User user = users.findById(userId).orElseThrow(UserNotFoundException::new);
        if (!user.hasPassword() || !passwordEncoder.matches(currentPassword == null ? "" : currentPassword, user.getPasswordHash())) {
            throw new InvalidCurrentPasswordException();
        }

        Instant validAfter = nextSecond();
        user.setPassword(passwordEncoder.encode(newPassword), validAfter);
        users.save(user);
        refreshTokens.revokeAllOfUser(userId);
        passwordChanged(user);
        return newSession(user, client, validAfter);
    }

    /** Same answer whether the e-mail exists or not (the controller also evens out the time). */
    @Transactional
    public void forgotPassword(String rawEmail, ClientInfo client) {
        String email = User.normalizeEmail(rawEmail);
        rateLimiter.consume(RateLimitRule.FORGOT_PASSWORD_BY_IP, client.ip());
        rateLimiter.consume(RateLimitRule.FORGOT_PASSWORD_BY_EMAIL, email);

        users.findByEmail(email)
                .filter(user -> user.isEnabled() && user.hasPassword())
                .ifPresent(user -> {
                    OneTimeTokenService.IssuedOneTimeToken token = oneTimeTokens.issue(user.getId(), TokenPurpose.RESET_PASSWORD);
                    publish(AuthEmailEvent.Type.RESET_PASSWORD, user, links.resetPassword(token.value()), token.expiresAt());
                });
    }

    /** Same answer whether the e-mail exists / is verified or not. */
    @Transactional
    public void resendVerification(String rawEmail, ClientInfo client) {
        String email = User.normalizeEmail(rawEmail);
        rateLimiter.consume(RateLimitRule.RESEND_VERIFICATION_BY_IP, client.ip());
        rateLimiter.consume(RateLimitRule.RESEND_VERIFICATION_BY_EMAIL, email);

        users.findByEmail(email)
                .filter(user -> user.isEnabled() && user.hasPassword() && !user.isEmailVerified())
                .ifPresent(user -> {
                    OneTimeTokenService.IssuedOneTimeToken token = oneTimeTokens.issue(user.getId(), TokenPurpose.VERIFY_EMAIL);
                    publish(AuthEmailEvent.Type.VERIFY_EMAIL, user, links.verifyEmail(token.value()), token.expiresAt());
                });
    }

    @Transactional
    public void verifyEmail(String token) {
        User user = activeUser(oneTimeTokens.consume(token, TokenPurpose.VERIFY_EMAIL));
        user.markEmailVerified(clock.instant());
        users.save(user);
    }

    /** The link came to the e-mail, so it also proves the e-mail. */
    @Transactional
    public void resetPassword(String token, String newPassword) {
        User user = activeUser(oneTimeTokens.consume(token, TokenPurpose.RESET_PASSWORD));
        user.setPassword(passwordEncoder.encode(newPassword), nextSecond());
        user.markEmailVerified(clock.instant());
        users.save(user);
        refreshTokens.revokeAllOfUser(user.getId());
        passwordChanged(user);
    }

    /** Invited admin defines the first password; this also marks the e-mail as verified (SPEC §5.2). */
    @Transactional
    public void acceptInvite(String token, String newPassword) {
        User user = activeUser(oneTimeTokens.consume(token, TokenPurpose.ADMIN_INVITE));
        user.setPassword(passwordEncoder.encode(newPassword), nextSecond());
        user.markEmailVerified(clock.instant());
        users.save(user);
        log.info("Invite accepted: user={}", user.getId());
    }

    // ---------------------------------------------------------------- helpers

    private User activeUser(UUID userId) {
        return users.findById(userId).filter(User::isEnabled).orElseThrow(InvalidOneTimeTokenException::new);
    }

    private TokenResponse newSession(User user, ClientInfo client, Instant issuedAt) {
        AccessTokenIssuer.IssuedAccessToken access = issuedAt == null ? accessTokens.issue(user) : accessTokens.issue(user, issuedAt);
        return response(access, refreshTokens.startFamily(user.getId(), client));
    }

    private TokenResponse response(AccessTokenIssuer.IssuedAccessToken access, RefreshTokenService.IssuedRefreshToken refresh) {
        Instant now = clock.instant();
        return new TokenResponse(
                access.value(),
                refresh.value(),
                Math.max(0, access.expiresAt().getEpochSecond() - now.getEpochSecond()),
                Math.max(0, refresh.token().getExpiresAt().getEpochSecond() - now.getEpochSecond()));
    }

    private void passwordChanged(User user) {
        publish(AuthEmailEvent.Type.PASSWORD_CHANGED, user, null, null);
    }

    private void publish(AuthEmailEvent.Type type, User user, String link, Instant expiresAt) {
        events.publishEvent(AuthEmailEvent.of(type, user.getEmail(), link, expiresAt, clock.instant()));
    }

    /**
     * tokens_valid_after = next whole second (SPEC §6.2). JWT iat has second precision: every
     * token issued up to now has iat < this value and is rejected.
     */
    private Instant nextSecond() {
        return clock.instant().truncatedTo(ChronoUnit.SECONDS).plusSeconds(1);
    }
}
