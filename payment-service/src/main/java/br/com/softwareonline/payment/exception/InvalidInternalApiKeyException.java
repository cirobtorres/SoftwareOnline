package br.com.softwareonline.payment.exception;

import org.springframework.http.HttpStatus;

public class InvalidInternalApiKeyException extends PaymentException {
    public InvalidInternalApiKeyException() {
        super(HttpStatus.UNAUTHORIZED, "Chamada não autorizada", "Chave interna ausente ou inválida", null);
    }
}
