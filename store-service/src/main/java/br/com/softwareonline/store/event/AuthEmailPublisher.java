package br.com.softwareonline.store.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AuthEmailPublisher {
    private static final Logger log = LoggerFactory.getLogger(AuthEmailPublisher.class);

    // Binding name configured in application.yaml (spring.cloud.stream.bindings)
    static final String BINDING = "authEmails-out-0";

    private final StreamBridge streamBridge;

    public AuthEmailPublisher(StreamBridge streamBridge) {
        this.streamBridge = streamBridge;
    }

    // AFTER_COMMIT: the token in the link exists in the database before the e-mail goes out
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void publish(AuthEmailEvent event) {
        // Never log event.link() or event.to() together with the link: the link is a credential
        if (streamBridge.send(BINDING, event)) {
            log.info("Auth e-mail event published: id={} type={}", event.eventId(), event.type());
        } else {
            log.error("Failed to publish auth e-mail event: id={} type={}", event.eventId(), event.type());
        }
    }
}
