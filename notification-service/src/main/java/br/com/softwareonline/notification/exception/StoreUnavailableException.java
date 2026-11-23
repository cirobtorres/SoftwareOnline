package br.com.softwareonline.notification.exception;

/** The store-service could not be reached or answered with an error: the message is retried later. */
public class StoreUnavailableException extends RuntimeException {
    public StoreUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
