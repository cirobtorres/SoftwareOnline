package br.com.softwareonline.payment.gateway;

import br.com.softwareonline.payment.dto.OrderSnapshot;

import java.util.Optional;

/** Exit point to the payment provider (Mercado Pago). */
public interface PaymentGateway {

    GatewayPreference createPreference(OrderSnapshot order);

    /** Empty if provider do not recognize this payment. */
    Optional<GatewayPayment> findPayment(long paymentId);
}
