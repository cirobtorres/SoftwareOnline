package br.com.softwareonline.payment.exception;

import org.springframework.http.HttpStatus;

public class PaymentGatewayException extends PaymentException {
    public PaymentGatewayException(String message, Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, "Falha no provedor de pagamento", message, cause);
    }
}
