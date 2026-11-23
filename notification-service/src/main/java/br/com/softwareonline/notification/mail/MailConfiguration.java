package br.com.softwareonline.notification.mail;

import br.com.softwareonline.notification.config.NotificationProperties;
import com.resend.Resend;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

@Configuration
public class MailConfiguration {
    private static final Logger log = LoggerFactory.getLogger(MailConfiguration.class);

    @Bean
    public EmailSender emailSender(NotificationProperties properties, Environment environment) {
        String apiKey = properties.resendApiKey();

        if (apiKey == null || apiKey.isBlank()) {
            // Fail fast: a production service that "sends" e-mails only to the log would hide lost licenses
            if (!environment.acceptsProfiles(Profiles.of("development"))) {
                throw new IllegalStateException("RESEND_API_KEY is required outside the development profile");
            }
            log.warn("RESEND_API_KEY empty: e-mails will only be logged, NOT sent");
            return new LoggingEmailSender();
        }

        return new ResendEmailSender(new Resend(apiKey), properties.mailFrom());
    }
}
