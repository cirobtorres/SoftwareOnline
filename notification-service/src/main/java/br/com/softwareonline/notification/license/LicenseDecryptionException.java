package br.com.softwareonline.notification.license;

/**
 * A license key of the event could not be decrypted. Thrown up to the binder: the message is
 * retried and then goes to the DLQ (not lost; fix LICENSE_KEY_ENCRYPTION_KEY and move it back).
 * The message has the key id only, never key material.
 */
public class LicenseDecryptionException extends RuntimeException {
    public LicenseDecryptionException(String message, Throwable cause) {
        super(message, cause, false, false);
    }
}
