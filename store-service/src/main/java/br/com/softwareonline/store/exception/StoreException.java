package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

/**
 * Raiz das exceções de negócio do store-service; cada filha define seu status HTTP.
 * {@code code} (opcional) é o código estável do SPEC §6.6 que o cliente usa para reagir ao erro.
 */
public abstract class StoreException extends RuntimeException {
    private final HttpStatus status;
    private final String title;
    private final String code;

    protected StoreException(HttpStatus status, String title, String message, Throwable cause) {
        this(status, null, title, message, cause);
    }

    protected StoreException(HttpStatus status, String code, String title, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.code = code;
        this.title = title;
    }

    public HttpStatus getStatus() { return status; }
    public String getTitle() { return title; }
    public String getCode() { return code; }
}
