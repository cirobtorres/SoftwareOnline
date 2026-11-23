package br.com.softwareonline.notification.exception;

/** The e-mail provider refused or failed to send the message: the message is retried later. */
public class EmailDeliveryException extends RuntimeException {
    public EmailDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
