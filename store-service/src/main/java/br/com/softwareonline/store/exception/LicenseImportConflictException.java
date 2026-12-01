package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

/** Two imports of the same keys at the same time: the database unique index stopped one of them. */
public class LicenseImportConflictException extends StoreException {
    public LicenseImportConflictException() {
        super(HttpStatus.CONFLICT, "IMPORT_CONFLICT", "Importação simultânea",
                "Outra importação com as mesmas chaves terminou agora. Importe de novo: as repetidas serão contadas como duplicadas.", null);
    }
}
