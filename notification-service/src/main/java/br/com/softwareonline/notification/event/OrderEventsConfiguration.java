package br.com.softwareonline.notification.event;

import br.com.softwareonline.notification.service.NotificationService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.function.Consumer;

@Configuration
public class OrderEventsConfiguration {

    // The bean name links to the binding "orderEvents-in-0" in application.yaml
    @Bean
    public Consumer<OrderStatusChangedEvent> orderEvents(NotificationService service) {
        return service::handle;
    }
}
