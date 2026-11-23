package br.com.softwareonline.payment.gateway;

import java.math.BigDecimal;

public record GatewayPayment(
        Long id,
        String externalReference,
        String status,
        String statusDetail,
        BigDecimal amount
) {}
