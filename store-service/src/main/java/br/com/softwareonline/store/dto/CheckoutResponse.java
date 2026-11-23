package br.com.softwareonline.store.dto;

import br.com.softwareonline.store.service.CheckoutResult;

import java.math.BigDecimal;
import java.util.UUID;

public record CheckoutResponse(
        UUID publicToken,
        BigDecimal total,
        String checkoutUrl
) {
    public static CheckoutResponse from(CheckoutResult result) {
        return new CheckoutResponse(
                result.order().publicToken(),
                result.order().total(),
                result.checkoutUrl());
    }
}
