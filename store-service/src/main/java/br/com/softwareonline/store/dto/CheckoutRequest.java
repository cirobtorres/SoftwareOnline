package br.com.softwareonline.store.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CheckoutRequest(
        @NotNull UUID cartId,
        @NotBlank @Email @Size(max = 254) String payerEmail
) {}
