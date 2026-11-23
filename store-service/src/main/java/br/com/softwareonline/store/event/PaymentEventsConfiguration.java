package br.com.softwareonline.store.event;

import br.com.softwareonline.store.service.OrderService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.function.Consumer;

@Configuration
public class PaymentEventsConfiguration {

    // O nome do bean liga com o binding "paymentEvents-in-0" do application.yaml
    @Bean
    public Consumer<PaymentStatusChangedEvent> paymentEvents(OrderService orderService) {
        return orderService::applyPaymentEvent;
    }
}
