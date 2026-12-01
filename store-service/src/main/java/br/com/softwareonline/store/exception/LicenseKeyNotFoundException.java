package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

public class LicenseKeyNotFoundException extends StoreException {
    public LicenseKeyNotFoundException() {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", "Não encontrado", "Chave não encontrada.", null);
    }
}
