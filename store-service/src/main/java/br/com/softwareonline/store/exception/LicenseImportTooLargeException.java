package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class LicenseImportTooLargeException extends StoreException {
    public LicenseImportTooLargeException(int max) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Importação grande demais",
                "Importe no máximo " + max + " linhas por vez.", null);
    }
}
