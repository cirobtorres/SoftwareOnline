package br.com.softwareonline.store.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of /verify-email. */
public record OneTimeTokenRequest(@NotBlank @Size(max = 128) String token) {
    @Override
    public String toString() {
        return "OneTimeTokenRequest[***]";
    }
}
