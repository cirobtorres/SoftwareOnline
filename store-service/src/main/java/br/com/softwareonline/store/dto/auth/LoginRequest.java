package br.com.softwareonline.store.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// No @Email nor password policy here: login errors are always generic
public record LoginRequest(
        @NotBlank(message = "Informe o e-mail.") @Size(max = 254) String email,
        @NotBlank(message = "Informe a senha.") @Size(max = 128) String password
) {
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + ", password=***]";
    }
}
