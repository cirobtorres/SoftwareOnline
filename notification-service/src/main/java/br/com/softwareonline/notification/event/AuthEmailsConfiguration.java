package br.com.softwareonline.notification.event;

import br.com.softwareonline.notification.service.NotificationService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.function.Consumer;

@Configuration
public class AuthEmailsConfiguration {

    // The bean name links to the binding "authEmails-in-0" in application.yaml
    @Bean
    public Consumer<AuthEmailEvent> authEmails(NotificationService service) {
        return service::handleAuthEmail;
    }
}
