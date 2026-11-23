package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class PaymentServiceException extends StoreException {
    public PaymentServiceException(String message, Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, "Falha ao iniciar o pagamento", message, cause);
    }
}
