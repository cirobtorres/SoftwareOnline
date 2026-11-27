package br.com.softwareonline.store.config.security;

import br.com.softwareonline.store.domain.User;
import br.com.softwareonline.store.repository.UserRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Turns a signature-valid JWT into the authentication, checking the user on every request
 * (SPEC §6.2): rejects tokens whose iat is before users.tokens_valid_after (password changed,
 * signed out everywhere) and tokens of disabled users. That makes revocation immediate,
 * without waiting for the 15 minutes of the access token.
 *
 * The authorities come from the database (current role), not from the "roles" claim, so a role
 * change also applies immediately. SUPER_ADMIN gets ROLE_SUPER_ADMIN and ROLE_ADMIN.
 */
@Component
public class RevocationAwareJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository users;

    public RevocationAwareJwtConverter(UserRepository users) {
        this.users = users;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        UUID userId;
        try {
            userId = UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new RevokedTokenException("sub inválido");
        }

        User user = users.findById(userId).orElseThrow(() -> new RevokedTokenException("usuário inexistente"));
        if (!user.isEnabled()) {
            throw new RevokedTokenException("usuário desabilitado");
        }

        Instant issuedAt = jwt.getIssuedAt();
        if (issuedAt == null || issuedAt.isBefore(user.getTokensValidAfter())) {
            throw new RevokedTokenException("token emitido antes de tokens_valid_after");
        }

        List<SimpleGrantedAuthority> authorities = user.getRole().granted().stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
                .toList();
        return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
    }
}
