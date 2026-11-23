package br.com.softwareonline.payment.service;

import br.com.softwareonline.payment.domain.Payment;

/** @param created=false when the order had already gone through checkout and the existing one was reused */
public record CheckoutResult(
        Payment payment,
        boolean created
) {}
