package br.com.softwareonline.payment.exception;

import org.springframework.http.HttpStatus;

/** Raiz das exceções de negócio do payment-service; cada filha define seu status HTTP. */
public abstract class PaymentException extends RuntimeException {
    private final HttpStatus status;
    private final String title;

    protected PaymentException(HttpStatus status, String title, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.title = title;
    }

    public HttpStatus getStatus() { return status; }
    public String getTitle() { return title; }
}
