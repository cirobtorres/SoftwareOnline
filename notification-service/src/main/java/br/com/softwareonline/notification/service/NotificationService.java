package br.com.softwareonline.notification.service;

import br.com.softwareonline.notification.client.StoreClient;
import br.com.softwareonline.notification.dto.OrderLicenses;
import br.com.softwareonline.notification.event.OrderStatusChangedEvent;
import br.com.softwareonline.notification.mail.EmailSender;
import br.com.softwareonline.notification.mail.EmailTemplates;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final StoreClient storeClient;
    private final EmailTemplates templates;
    private final EmailSender sender;

    public NotificationService(StoreClient storeClient, EmailTemplates templates, EmailSender sender) {
        this.storeClient = storeClient;
        this.templates = templates;
        this.sender = sender;
    }

    /**
     * Any exception here makes RabbitMQ redeliver the event (retries, then the dead-letter queue).
     * That is intended for temporary failures (store or Resend down). Cases that retrying cannot fix
     * are only logged and finish normally.
     */
    public void handle(OrderStatusChangedEvent event) {
        if (event.payerEmail() == null || event.payerEmail().isBlank()) {
            log.error("Event without e-mail, ignored: order={} status={}", event.orderId(), event.status());
            return;
        }

        String status = event.status() == null ? "" : event.status();
        switch (status) {
            case "PAID" -> handlePaid(event);
            case "REFUNDED" -> sender.send(templates.orderRefunded(event));
            default -> log.debug("No e-mail for status {} (order={})", status, event.orderId());
        }
    }

    private void handlePaid(OrderStatusChangedEvent event) {
        // The store already knows it ran out of stock: tell the customer the payment was received
        if (!event.licensesIssued()) {
            sender.send(templates.orderPaidPending(event));
            return;
        }

        Optional<OrderLicenses> licenses = storeClient.findLicenses(event.orderId());
        if (licenses.isEmpty()) {
            log.warn("Order {} is not deliverable anymore (not paid or unknown), no e-mail sent", event.orderId());
            return;
        }

        if (!licenses.get().isComplete()) {
            log.error("Order {} says keys were issued, but the store returned incomplete keys. Sending the 'preparing' e-mail",
                    event.orderId());
            sender.send(templates.orderPaidPending(event));
            return;
        }

        sender.send(templates.orderPaidWithLicenses(event, licenses.get()));
    }
}
