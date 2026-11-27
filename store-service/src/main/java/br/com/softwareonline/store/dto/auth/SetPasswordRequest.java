package br.com.softwareonline.store.dto.auth;

import br.com.softwareonline.store.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of /reset-password and /accept-invite: the e-mail link token + the new password. */
public record SetPasswordRequest(
        @NotBlank @Size(max = 128) String token,
        @StrongPassword String newPassword
) {
    @Override
    public String toString() {
        return "SetPasswordRequest[***]";
    }
}
