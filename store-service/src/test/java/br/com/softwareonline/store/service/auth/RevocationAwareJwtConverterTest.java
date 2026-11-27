package br.com.softwareonline.store.service.auth;

import br.com.softwareonline.store.config.security.RevocationAwareJwtConverter;
import br.com.softwareonline.store.config.security.RevokedTokenException;
import br.com.softwareonline.store.domain.User;
import br.com.softwareonline.store.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RevocationAwareJwtConverterTest {

    @Mock UserRepository users;

    final Instant validAfter = Instant.parse("2026-11-24T12:00:00Z");

    private User user() {
        User user = User.verifiedAdmin("admin@exemplo.com", "hash", validAfter);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }

    private static Jwt jwt(User user, Instant issuedAt) {
        return Jwt.withTokenValue("t").header("alg", "RS256")
                .subject(user.getId().toString()).issuedAt(issuedAt).expiresAt(issuedAt.plusSeconds(900))
                .claim("roles", List.of("ADMIN")).build();
    }

    @Test
    void acceptsTokenIssuedAtOrAfterTokensValidAfter() {
        User user = user();
        when(users.findById(user.getId())).thenReturn(Optional.of(user));

        var authentication = new RevocationAwareJwtConverter(users).convert(jwt(user, validAfter));
        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ADMIN");
    }

    @Test
    void superUserGetsBothAuthorities() {
        User root = User.superAdmin("root@exemplo.com", "hash", validAfter);
        ReflectionTestUtils.setField(root, "id", UUID.randomUUID());
        when(users.findById(root.getId())).thenReturn(Optional.of(root));

        var authentication = new RevocationAwareJwtConverter(users).convert(jwt(root, validAfter));
        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_SUPER_ADMIN", "ROLE_ADMIN");
    }

    @Test
    void rejectsTokenIssuedBeforeTokensValidAfter() {
        User user = user();
        when(users.findById(user.getId())).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> new RevocationAwareJwtConverter(users).convert(jwt(user, validAfter.minusSeconds(1))))
                .isInstanceOf(RevokedTokenException.class);
    }

    @Test
    void rejectsDisabledOrUnknownUser() {
        User disabled = user();
        ReflectionTestUtils.setField(disabled, "enabled", false);
        when(users.findById(disabled.getId())).thenReturn(Optional.of(disabled));
        assertThatThrownBy(() -> new RevocationAwareJwtConverter(users).convert(jwt(disabled, validAfter)))
                .isInstanceOf(RevokedTokenException.class);

        User gone = user();
        when(users.findById(gone.getId())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> new RevocationAwareJwtConverter(users).convert(jwt(gone, validAfter)))
                .isInstanceOf(RevokedTokenException.class);
    }
}
