package br.com.softwareonline.store.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of /forgot-password and /resend-verification. */
public record EmailRequest(@NotBlank(message = "Informe o e-mail.") @Size(max = 254) String email) {}
