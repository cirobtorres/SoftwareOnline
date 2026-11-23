package br.com.softwareonline.store.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class OrderEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);

    // Binding name configured in application.yaml (spring.cloud.stream.bindings)
    static final String BINDING = "orderEvents-out-0";

    private final StreamBridge streamBridge;

    public OrderEventPublisher(StreamBridge streamBridge) {
        this.streamBridge = streamBridge;
    }

    // AFTER_COMMIT: only tell the rest of the system after the database confirmed the change
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(OrderStatusChangedEvent event) {
        boolean sent = streamBridge.send(BINDING, event);
        if (sent) {
            log.info("Event published: order={} status={}", event.orderId(), event.status());
        } else {
            log.error("Failed to publish event: order={} status={}", event.orderId(), event.status());
        }
    }
}
