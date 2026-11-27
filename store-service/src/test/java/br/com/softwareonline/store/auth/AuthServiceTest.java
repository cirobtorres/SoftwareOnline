package br.com.softwareonline.store.auth;

import br.com.softwareonline.store.config.AuthProperties;
import br.com.softwareonline.store.domain.RefreshToken;
import br.com.softwareonline.store.domain.TokenPurpose;
import br.com.softwareonline.store.domain.User;
import br.com.softwareonline.store.dto.auth.TokenResponse;
import br.com.softwareonline.store.event.AuthEmailEvent;
import br.com.softwareonline.store.exception.InvalidCredentialsException;
import br.com.softwareonline.store.exception.InvalidCurrentPasswordException;
import br.com.softwareonline.store.exception.RateLimitedException;
import br.com.softwareonline.store.repository.UserRepository;
import br.com.softwareonline.store.service.auth.AccessTokenIssuer;
import br.com.softwareonline.store.service.auth.AuthLinks;
import br.com.softwareonline.store.service.auth.AuthService;
import br.com.softwareonline.store.service.auth.ClientInfo;
import br.com.softwareonline.store.service.auth.OneTimeTokenService;
import br.com.softwareonline.store.service.auth.RefreshTokenService;
import br.com.softwareonline.store.service.auth.ratelimit.RateLimitRule;
import br.com.softwareonline.store.service.auth.ratelimit.RateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceTest {
    static final String PASSWORD = "Senha#2026";

    @Mock UserRepository users;
    @Mock AccessTokenIssuer accessTokens;
    @Mock RefreshTokenService refreshTokens;
    @Mock OneTimeTokenService oneTimeTokens;
    @Mock RateLimiter rateLimiter;
    @Mock ApplicationEventPublisher events;

    final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    final AuthProperties properties = AuthTestSupport.properties();
    final AuthTestSupport.MutableClock clock = new AuthTestSupport.MutableClock(Instant.parse("2026-11-24T12:00:00.500Z"));
    final ClientInfo client = new ClientInfo("200.1.2.3", "JUnit");

    AuthService service;
    User admin;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, encoder, accessTokens, refreshTokens, oneTimeTokens, rateLimiter, events,
                new AuthLinks(properties), properties, clock);

        admin = User.verifiedAdmin("admin@exemplo.com", encoder.encode(PASSWORD), Instant.EPOCH);
        ReflectionTestUtils.setField(admin, "id", UUID.randomUUID());
        when(users.findByEmail("admin@exemplo.com")).thenReturn(Optional.of(admin));
        when(users.findById(admin.getId())).thenReturn(Optional.of(admin));

        Instant now = clock.instant();
        when(accessTokens.issue(any(User.class))).thenReturn(new AccessTokenIssuer.IssuedAccessToken("access", now, now.plus(Duration.ofMinutes(15))));
        when(accessTokens.issue(any(User.class), any(Instant.class)))
                .thenAnswer(call -> new AccessTokenIssuer.IssuedAccessToken("access", call.getArgument(1), call.<Instant>getArgument(1).plus(Duration.ofMinutes(15))));
        RefreshToken row = RefreshToken.issue(admin.getId(), UUID.randomUUID(), "hash", now, Duration.ofDays(30), null, null);
        when(refreshTokens.startFamily(eq(admin.getId()), any())).thenReturn(new RefreshTokenService.IssuedRefreshToken("refresh", row));
    }

    @Test
    void loginNormalizesTheEmailAndResetsTheFailureCount() {
        ReflectionTestUtils.setField(admin, "failedAttempts", 3);

        TokenResponse tokens = service.login("  Admin@Exemplo.COM ", PASSWORD, client);

        assertThat(tokens.accessToken()).isEqualTo("access");
        assertThat(tokens.refreshToken()).isEqualTo("refresh");
        assertThat(admin.getFailedAttempts()).isZero();
        assertThat(admin.getLastLoginAt()).isEqualTo(clock.instant());
        verify(rateLimiter).consume(RateLimitRule.LOGIN_BY_IP, "200.1.2.3");
        verify(rateLimiter).consume(RateLimitRule.LOGIN_BY_EMAIL, "admin@exemplo.com");
    }

    @Test
    void wrongPasswordCountsTowardTheLock() {
        assertThatThrownBy(() -> service.login("admin@exemplo.com", "Errada#2026", client))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(users).registerFailedLogin(admin.getId(), 5, clock.instant().plus(Duration.ofMinutes(15)), clock.instant());
    }

    @Test
    void unknownEmailLockedDisabledAndUnverifiedAllLookTheSame() {
        when(users.findByEmail("nobody@exemplo.com")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.login("nobody@exemplo.com", PASSWORD, client)).isInstanceOf(InvalidCredentialsException.class);

        ReflectionTestUtils.setField(admin, "lockedUntil", clock.instant().plusSeconds(60));
        assertThatThrownBy(() -> service.login("admin@exemplo.com", PASSWORD, client)).isInstanceOf(InvalidCredentialsException.class);
        ReflectionTestUtils.setField(admin, "lockedUntil", null);

        ReflectionTestUtils.setField(admin, "emailVerifiedAt", null);
        assertThatThrownBy(() -> service.login("admin@exemplo.com", PASSWORD, client)).isInstanceOf(InvalidCredentialsException.class);

        // A locked account does not count more failures; none of these issued tokens
        verify(users, never()).registerFailedLogin(any(), anyInt(), any(), any());
        verify(refreshTokens, never()).startFamily(any(), any());
    }

    @Test
    void rateLimitStopsBeforeLookingUpTheUser() {
        doThrow(new RateLimitedException()).when(rateLimiter).consume(RateLimitRule.LOGIN_BY_IP, "200.1.2.3");

        assertThatThrownBy(() -> service.login("admin@exemplo.com", PASSWORD, client)).isInstanceOf(RateLimitedException.class);
        verify(users, never()).findByEmail(any());
    }

    @Test
    void changePasswordRevokesEverythingAndReturnsAPairThatSurvivesTheRevocation() {
        TokenResponse tokens = service.changePassword(admin.getId(), PASSWORD, "Nova#Senha1", client);

        Instant validAfter = Instant.parse("2026-11-24T12:00:01Z"); // next whole second
        assertThat(admin.getTokensValidAfter()).isEqualTo(validAfter);
        assertThat(encoder.matches("Nova#Senha1", admin.getPasswordHash())).isTrue();
        verify(refreshTokens).revokeAllOfUser(admin.getId());
        verify(accessTokens).issue(admin, validAfter); // iat = tokens_valid_after: not rejected
        assertThat(tokens.refreshToken()).isEqualTo("refresh");

        ArgumentCaptor<AuthEmailEvent> event = ArgumentCaptor.forClass(AuthEmailEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().type()).isEqualTo("PASSWORD_CHANGED");
        assertThat(event.getValue().link()).isNull();
    }

    @Test
    void changePasswordChecksTheCurrentOne() {
        assertThatThrownBy(() -> service.changePassword(admin.getId(), "Errada#2026", "Nova#Senha1", client))
                .isInstanceOf(InvalidCurrentPasswordException.class);
        verify(refreshTokens, never()).revokeAllOfUser(any());
    }

    @Test
    void forgotPasswordForUnknownEmailDoesNothingVisible() {
        when(users.findByEmail("nobody@exemplo.com")).thenReturn(Optional.empty());

        service.forgotPassword("nobody@exemplo.com", client);

        verifyNoInteractions(oneTimeTokens, events);
    }

    @Test
    void forgotPasswordSendsTheResetLink() {
        when(oneTimeTokens.issue(admin.getId(), TokenPurpose.RESET_PASSWORD))
                .thenReturn(new OneTimeTokenService.IssuedOneTimeToken("tok", clock.instant().plus(Duration.ofMinutes(15))));

        service.forgotPassword("ADMIN@exemplo.com", client);

        ArgumentCaptor<AuthEmailEvent> event = ArgumentCaptor.forClass(AuthEmailEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().type()).isEqualTo("RESET_PASSWORD");
        assertThat(event.getValue().to()).isEqualTo("admin@exemplo.com");
        assertThat(event.getValue().link()).isEqualTo("http://localhost:3000/admin/redefinir-senha?token=tok");
    }

    @Test
    void logoutAllMovesTokensValidAfterAndRevokesRefreshTokens() {
        service.logoutAll(admin.getId());

        assertThat(admin.getTokensValidAfter()).isEqualTo(Instant.parse("2026-11-24T12:00:01Z"));
        verify(refreshTokens).revokeAllOfUser(admin.getId());
    }
}
