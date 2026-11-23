package br.com.softwareonline.payment.exception;

import org.springframework.http.HttpStatus;

public class InvalidWebhookSignatureException extends PaymentException {
    public InvalidWebhookSignatureException() {
        super(HttpStatus.UNAUTHORIZED, "Webhook não autorizado", "Assinatura do webhook inválida", null);
    }
}
