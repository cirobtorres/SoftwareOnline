package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class LicenseKeyNotRevocableException extends StoreException {
    public LicenseKeyNotRevocableException(String status) {
        super(HttpStatus.CONFLICT, "LICENSE_KEY_NOT_REVOCABLE", "Chave não revogável",
                "Só chaves disponíveis podem ser revogadas (esta está " + status + ").", null);
    }
}
