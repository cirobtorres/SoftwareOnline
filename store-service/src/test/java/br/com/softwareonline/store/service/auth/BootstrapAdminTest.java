package br.com.softwareonline.store.service.auth;

import br.com.softwareonline.store.auth.AuthTestSupport;
import br.com.softwareonline.store.config.AuthProperties;
import br.com.softwareonline.store.domain.User;
import br.com.softwareonline.store.domain.UserRole;
import br.com.softwareonline.store.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BootstrapAdminTest {

    @Mock UserRepository users;

    private BootstrapAdmin seed(String email, String password) {
        AuthProperties base = AuthTestSupport.properties();
        AuthProperties properties = new AuthProperties(base.jwt(), new AuthProperties.Bootstrap(email, password),
                base.frontendUrl(), base.bffApiKey(), base.accessTokenTtl(), base.refreshTokenTtl(), base.refreshReuseGrace(),
                base.maxFailedAttempts(), base.lockDuration(), base.verifyEmailTtl(), base.resetPasswordTtl(), base.inviteTtl(),
                Duration.ZERO);
        return new BootstrapAdmin(users, new BCryptPasswordEncoder(4), properties, Clock.systemUTC());
    }

    @Test
    void createsTheSuperUserVerifiedAndNormalizedEvenWhenOtherAdminsExist() {
        when(users.findFirstByRole(UserRole.SUPER_ADMIN)).thenReturn(Optional.empty());
        when(users.findByEmail("root@exemplo.com")).thenReturn(Optional.empty());

        assertThat(seed(" Root@Exemplo.com ", "Senha#2026").ensureSuperAdmin()).isEqualTo(BootstrapAdmin.Outcome.CREATED);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("root@exemplo.com");
        assertThat(saved.getValue().getRole()).isEqualTo(UserRole.SUPER_ADMIN);
        assertThat(saved.getValue().isEmailVerified()).isTrue();
        assertThat(saved.getValue().getPasswordHash()).startsWith("$2");
    }

    @Test
    void existingSuperUserIsLeftAloneAndThePasswordIsNeverOverwritten() {
        User root = User.superAdmin("root@exemplo.com", "hash-antigo", Instant.EPOCH);
        when(users.findFirstByRole(UserRole.SUPER_ADMIN)).thenReturn(Optional.of(root));
        when(users.findByEmail("root@exemplo.com")).thenReturn(Optional.of(root));

        assertThat(seed("root@exemplo.com", "Outra#Senha1").ensureSuperAdmin()).isEqualTo(BootstrapAdmin.Outcome.ALREADY_EXISTS);

        assertThat(root.getPasswordHash()).isEqualTo("hash-antigo");
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void existingAdminNamedInTheEnvironmentIsPromoted() {
        User admin = User.verifiedAdmin("root@exemplo.com", "hash", Instant.EPOCH);
        when(users.findFirstByRole(UserRole.SUPER_ADMIN)).thenReturn(Optional.empty());
        when(users.findByEmail("root@exemplo.com")).thenReturn(Optional.of(admin));

        // No password needed to promote: it stays the admin's own
        assertThat(seed("root@exemplo.com", null).ensureSuperAdmin()).isEqualTo(BootstrapAdmin.Outcome.PROMOTED);

        assertThat(admin.isSuperAdmin()).isTrue();
        assertThat(admin.getPasswordHash()).isEqualTo("hash");
    }

    @Test
    void neverCreatesASecondSuperUser() {
        User other = User.superAdmin("outro@exemplo.com", "hash", Instant.EPOCH);
        when(users.findFirstByRole(UserRole.SUPER_ADMIN)).thenReturn(Optional.of(other));
        when(users.findByEmail("root@exemplo.com")).thenReturn(Optional.empty());

        assertThat(seed("root@exemplo.com", "Senha#2026").ensureSuperAdmin()).isEqualTo(BootstrapAdmin.Outcome.SKIPPED);
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void refusesMissingOrWeakPasswordAndMissingEmail() {
        when(users.findFirstByRole(UserRole.SUPER_ADMIN)).thenReturn(Optional.empty());
        when(users.findByEmail("root@exemplo.com")).thenReturn(Optional.empty());

        assertThat(seed("root@exemplo.com", null).ensureSuperAdmin()).isEqualTo(BootstrapAdmin.Outcome.SKIPPED);
        assertThat(seed("root@exemplo.com", "fraca").ensureSuperAdmin()).isEqualTo(BootstrapAdmin.Outcome.SKIPPED);
        assertThat(seed(null, "Senha#2026").ensureSuperAdmin()).isEqualTo(BootstrapAdmin.Outcome.SKIPPED);
        verify(users, never()).saveAndFlush(any());
    }
}
