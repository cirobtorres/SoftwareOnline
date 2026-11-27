package br.com.softwareonline.store.auth;

import br.com.softwareonline.store.config.AuthProperties;
import br.com.softwareonline.store.domain.RefreshToken;
import br.com.softwareonline.store.domain.TokenPurpose;
import br.com.softwareonline.store.domain.User;
import br.com.softwareonline.store.exception.InvalidOneTimeTokenException;
import br.com.softwareonline.store.exception.RefreshReuseDetectedException;
import br.com.softwareonline.store.exception.RefreshTokenInvalidException;
import br.com.softwareonline.store.repository.OneTimeTokenRepository;
import br.com.softwareonline.store.repository.RefreshTokenRepository;
import br.com.softwareonline.store.repository.UserRepository;
import br.com.softwareonline.store.service.auth.ClientInfo;
import br.com.softwareonline.store.service.auth.OneTimeTokenService;
import br.com.softwareonline.store.service.auth.RefreshTokenService;
import br.com.softwareonline.store.service.auth.SecureTokens;
import br.com.softwareonline.store.service.auth.TokenCleanupJob;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Auth rules against a real database (H2 in PostgreSQL mode, schema from the entities).
 * The services are built by hand with a movable clock.
 */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:store-auth;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "DOMAIN=http://localhost:3000"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AuthDataJpaTest {

    @Autowired UserRepository users;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired OneTimeTokenRepository oneTimeTokens;
    @Autowired EntityManager em;

    final AuthProperties properties = AuthTestSupport.properties();
    final AuthTestSupport.MutableClock clock = new AuthTestSupport.MutableClock(Instant.parse("2026-11-24T12:00:00Z"));
    final ClientInfo client = new ClientInfo("200.1.2.3", "JUnit");

    RefreshTokenService rotation;
    OneTimeTokenService singleUse;
    User admin;

    @BeforeEach
    void setUp() {
        rotation = new RefreshTokenService(refreshTokens, properties, clock);
        singleUse = new OneTimeTokenService(oneTimeTokens, properties, clock);
        admin = users.saveAndFlush(User.verifiedAdmin("admin@exemplo.com", "hash", clock.instant()));
    }

    private RefreshToken reload(UUID id) {
        em.flush(); // pending inserts first: clear() alone would discard them
        em.clear();
        return refreshTokens.findById(id).orElseThrow();
    }

    // ---------------------------------------------------------------- lock

    @Test
    void fifthFailureLocksForFifteenMinutesAndRestartsTheCount() {
        Instant now = clock.instant();
        for (int i = 1; i <= 4; i++) {
            users.registerFailedLogin(admin.getId(), 5, now.plus(Duration.ofMinutes(15)), now);
        }
        assertThat(users.findById(admin.getId()).orElseThrow().getFailedAttempts()).isEqualTo(4);
        assertThat(users.findById(admin.getId()).orElseThrow().isLocked(now)).isFalse();

        users.registerFailedLogin(admin.getId(), 5, now.plus(Duration.ofMinutes(15)), now);

        User locked = users.findById(admin.getId()).orElseThrow();
        assertThat(locked.isLocked(now)).isTrue();
        assertThat(locked.getLockedUntil()).isEqualTo(now.plus(Duration.ofMinutes(15)));
        assertThat(locked.getFailedAttempts()).isZero();
        assertThat(locked.isLocked(now.plus(Duration.ofMinutes(16)))).isFalse();
    }

    // ---------------------------------------------------------------- rotation

    @Test
    void rotationRevokesTheOldTokenAndLinksTheSuccessorInTheSameFamily() {
        RefreshTokenService.IssuedRefreshToken first = rotation.startFamily(admin.getId(), client);
        clock.advance(Duration.ofMinutes(5));

        RefreshTokenService.IssuedRefreshToken second = rotation.rotate(first.value(), client);

        RefreshToken old = reload(first.token().getId());
        assertThat(old.getRevokedAt()).isEqualTo(clock.instant());
        assertThat(old.getReplacedBy()).isEqualTo(second.token().getId());
        assertThat(second.token().getFamilyId()).isEqualTo(first.token().getFamilyId());
        assertThat(second.value()).isNotEqualTo(first.value());

        RefreshToken stored = reload(second.token().getId());
        assertThat(stored.getTokenHash()).isEqualTo(SecureTokens.sha256(second.value())); // only the hash
        assertThat(stored.getIp()).isEqualTo("200.1.2.3");
        assertThat(stored.getUserAgent()).isEqualTo("JUnit");
    }

    @Test
    void replayInsideTheWindowGetsAWorkingTokenWithoutAlarm() {
        RefreshTokenService.IssuedRefreshToken first = rotation.startFamily(admin.getId(), client);
        RefreshTokenService.IssuedRefreshToken second = rotation.rotate(first.value(), client);
        clock.advance(Duration.ofSeconds(10));

        RefreshTokenService.IssuedRefreshToken again = rotation.rotate(first.value(), client);

        assertThat(again.token().getFamilyId()).isEqualTo(first.token().getFamilyId());
        assertThat(reload(second.token().getId()).isRevoked()).isFalse(); // family intact
        assertThat(reload(again.token().getId()).isRevoked()).isFalse();
    }

    @Test
    void replayOutsideTheWindowRevokesTheWholeFamily() {
        RefreshTokenService.IssuedRefreshToken first = rotation.startFamily(admin.getId(), client);
        RefreshTokenService.IssuedRefreshToken second = rotation.rotate(first.value(), client);
        clock.advance(Duration.ofSeconds(16));

        assertThatThrownBy(() -> rotation.rotate(first.value(), client)).isInstanceOf(RefreshReuseDetectedException.class);

        assertThat(reload(second.token().getId()).isRevoked()).isTrue();
        // The legitimate holder of the successor is signed out too
        assertThatThrownBy(() -> rotation.rotate(second.value(), client)).isInstanceOf(RefreshTokenInvalidException.class);
    }

    @Test
    void replayInsideTheWindowAfterSignOutIsRefused() {
        RefreshTokenService.IssuedRefreshToken first = rotation.startFamily(admin.getId(), client);
        RefreshTokenService.IssuedRefreshToken second = rotation.rotate(first.value(), client);
        rotation.revokeFamilyOf(second.value());
        clock.advance(Duration.ofSeconds(5));

        assertThatThrownBy(() -> rotation.rotate(first.value(), client)).isInstanceOf(RefreshTokenInvalidException.class);
    }

    @Test
    void unknownExpiredOrSignedOutTokensAreInvalid() {
        assertThatThrownBy(() -> rotation.rotate("nao-existe", client)).isInstanceOf(RefreshTokenInvalidException.class);

        RefreshTokenService.IssuedRefreshToken signedOut = rotation.startFamily(admin.getId(), client);
        rotation.revokeFamilyOf(signedOut.value());
        assertThatThrownBy(() -> rotation.rotate(signedOut.value(), client)).isInstanceOf(RefreshTokenInvalidException.class);

        RefreshTokenService.IssuedRefreshToken old = rotation.startFamily(admin.getId(), client);
        clock.advance(Duration.ofDays(31));
        assertThatThrownBy(() -> rotation.rotate(old.value(), client)).isInstanceOf(RefreshTokenInvalidException.class);
    }

    // ---------------------------------------------------------------- single-use tokens

    @Test
    void singleUseTokenWorksOnceAndOnlyForItsPurpose() {
        OneTimeTokenService.IssuedOneTimeToken token = singleUse.issue(admin.getId(), TokenPurpose.RESET_PASSWORD);

        assertThatThrownBy(() -> singleUse.consume(token.value(), TokenPurpose.ADMIN_INVITE)).isInstanceOf(InvalidOneTimeTokenException.class);
        assertThat(singleUse.consume(token.value(), TokenPurpose.RESET_PASSWORD)).isEqualTo(admin.getId());
        assertThatThrownBy(() -> singleUse.consume(token.value(), TokenPurpose.RESET_PASSWORD)).isInstanceOf(InvalidOneTimeTokenException.class);
    }

    @Test
    void newTokenOfTheSamePurposeInvalidatesThePreviousOne() {
        OneTimeTokenService.IssuedOneTimeToken first = singleUse.issue(admin.getId(), TokenPurpose.VERIFY_EMAIL);
        OneTimeTokenService.IssuedOneTimeToken second = singleUse.issue(admin.getId(), TokenPurpose.VERIFY_EMAIL);
        OneTimeTokenService.IssuedOneTimeToken otherPurpose = singleUse.issue(admin.getId(), TokenPurpose.RESET_PASSWORD);

        assertThatThrownBy(() -> singleUse.consume(first.value(), TokenPurpose.VERIFY_EMAIL)).isInstanceOf(InvalidOneTimeTokenException.class);
        assertThat(singleUse.consume(second.value(), TokenPurpose.VERIFY_EMAIL)).isEqualTo(admin.getId());
        assertThat(singleUse.consume(otherPurpose.value(), TokenPurpose.RESET_PASSWORD)).isEqualTo(admin.getId());
    }

    @Test
    void expirationIs15MinutesOr48HoursForInvites() {
        OneTimeTokenService.IssuedOneTimeToken reset = singleUse.issue(admin.getId(), TokenPurpose.RESET_PASSWORD);
        OneTimeTokenService.IssuedOneTimeToken invite = singleUse.issue(admin.getId(), TokenPurpose.ADMIN_INVITE);
        assertThat(reset.expiresAt()).isEqualTo(clock.instant().plus(Duration.ofMinutes(15)));
        assertThat(invite.expiresAt()).isEqualTo(clock.instant().plus(Duration.ofHours(48)));

        clock.advance(Duration.ofMinutes(16));
        assertThatThrownBy(() -> singleUse.consume(reset.value(), TokenPurpose.RESET_PASSWORD)).isInstanceOf(InvalidOneTimeTokenException.class);
        assertThat(singleUse.consume(invite.value(), TokenPurpose.ADMIN_INVITE)).isEqualTo(admin.getId());
    }

    // ---------------------------------------------------------------- cleanup

    @Test
    void cleanupKeepsRevokedTokensUntilTheyExpire() {
        RefreshTokenService.IssuedRefreshToken revoked = rotation.startFamily(admin.getId(), client);
        rotation.revokeFamilyOf(revoked.value());
        OneTimeTokenService.IssuedOneTimeToken used = singleUse.issue(admin.getId(), TokenPurpose.VERIFY_EMAIL);
        singleUse.consume(used.value(), TokenPurpose.VERIFY_EMAIL);
        TokenCleanupJob job = new TokenCleanupJob(refreshTokens, oneTimeTokens, clock);

        clock.advance(Duration.ofDays(1));
        job.cleanUp();
        em.clear();
        assertThat(refreshTokens.count()).isEqualTo(1); // revoked but not expired: kept for reuse detection
        assertThat(oneTimeTokens.count()).isEqualTo(1); // used 1 day ago: kept

        clock.advance(Duration.ofDays(30));
        job.cleanUp();
        em.clear();
        assertThat(refreshTokens.count()).isZero();
        assertThat(oneTimeTokens.count()).isZero();
    }
}
