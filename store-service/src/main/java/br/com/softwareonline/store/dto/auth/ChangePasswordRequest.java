package br.com.softwareonline.store.dto.auth;

import br.com.softwareonline.store.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "Informe a senha atual.") @Size(max = 128) String currentPassword,
        @StrongPassword String newPassword
) {
    @Override
    public String toString() {
        return "ChangePasswordRequest[***]";
    }
}
