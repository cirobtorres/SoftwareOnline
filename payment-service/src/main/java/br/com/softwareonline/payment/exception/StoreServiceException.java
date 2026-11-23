package br.com.softwareonline.payment.exception;

import org.springframework.http.HttpStatus;

public class StoreServiceException extends PaymentException {
    public StoreServiceException(String message, Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, "Falha ao consultar o store-service", message, cause);
    }
}
