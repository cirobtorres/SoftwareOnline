package br.com.softwareonline.notification.license;

import br.com.softwareonline.notification.config.NotificationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LicenseConfiguration {

    /** Fails at startup if LICENSE_KEY_ENCRYPTION_KEY is missing or not 32 bytes. */
    @Bean
    public LicenseKeyDecryptor licenseKeyDecryptor(NotificationProperties properties) {
        return LicenseKeyDecryptor.fromBase64(properties.licenseKeyEncryptionKey());
    }
}
