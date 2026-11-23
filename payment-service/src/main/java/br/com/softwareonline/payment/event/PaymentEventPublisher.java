package br.com.softwareonline.payment.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class PaymentEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(PaymentEventPublisher.class);

    // Nome do binding configurado no application.yaml (spring.cloud.stream.bindings)
    static final String BINDING = "paymentEvents-out-0";

    private final StreamBridge streamBridge;

    public PaymentEventPublisher(StreamBridge streamBridge) {
        this.streamBridge = streamBridge;
    }

    // AFTER_COMMIT: só avisa o resto do sistema depois que o banco confirmou a mudança
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(PaymentStatusChangedEvent event) {
        boolean sent = streamBridge.send(BINDING, event);
        if (sent) {
            log.info("Evento publicado: pedido={} status={}", event.orderId(), event.status());
        } else {
            log.error("Falha ao publicar evento: pedido={} status={}", event.orderId(), event.status());
        }
    }
}
