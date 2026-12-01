package br.com.softwareonline.store.config;

import br.com.softwareonline.store.service.license.LicenseKeyCipher;
import br.com.softwareonline.store.service.license.LicenseKeyFingerprinter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Fails at startup when a license secret is missing or has the wrong size (never at the first sale). */
@Configuration
public class LicenseKeyConfiguration {

    @Bean
    public LicenseKeyCipher licenseKeyCipher(LicenseKeyProperties properties) {
        return LicenseKeyCipher.fromBase64(properties.encryptionKey());
    }

    @Bean
    public LicenseKeyFingerprinter licenseKeyFingerprinter(LicenseKeyProperties properties) {
        return LicenseKeyFingerprinter.fromBase64(properties.fingerprintSecret());
    }
}
