package br.com.softwareonline.store.dto.auth;

import br.com.softwareonline.store.domain.User;

import java.time.Instant;
import java.util.UUID;

/** GET /me: the JWT has no e-mail, the web reads the user data here. */
public record MeResponse(
        UUID id,
        String email,
        String role,
        boolean emailVerified,
        Instant lastLoginAt
) {
    public static MeResponse from(User user) {
        return new MeResponse(user.getId(), user.getEmail(), user.getRole().name(), user.isEmailVerified(), user.getLastLoginAt());
    }
}
