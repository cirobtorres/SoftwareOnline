package br.com.softwareonline.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * O chamador informa SÓ qual pedido cobrar. Itens, preços e e-mail NUNCA vêm do chamador:
 * o payment-service os busca no store-service (ver OrderClient).
 */
public record CheckoutRequest(
        @NotBlank @Size(max = 64) String orderId
) {}
