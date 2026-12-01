package br.com.softwareonline.notification.service;

import br.com.softwareonline.notification.client.StoreClient;
import br.com.softwareonline.notification.event.AuthEmailEvent;
import br.com.softwareonline.notification.event.OrderStatusChangedEvent;
import br.com.softwareonline.notification.license.DeliveredLicense;
import br.com.softwareonline.notification.license.LicenseKeyDecryptor;
import br.com.softwareonline.notification.mail.Email;
import br.com.softwareonline.notification.mail.EmailSender;
import br.com.softwareonline.notification.mail.EmailTemplates;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final StoreClient storeClient;
    private final EmailTemplates templates;
    private final EmailSender sender;
    private final LicenseKeyDecryptor decryptor;

    public NotificationService(StoreClient storeClient, EmailTemplates templates, EmailSender sender, LicenseKeyDecryptor decryptor) {
        this.storeClient = storeClient;
        this.templates = templates;
        this.sender = sender;
        this.decryptor = decryptor;
    }

    /**
     * Any exception here makes RabbitMQ redeliver the event (retries, then the dead-letter queue).
     * That is intended for temporary failures (store or Resend down) and for keys that do not
     * decrypt (kept in the DLQ instead of lost). Cases that retrying cannot fix and that lose
     * nothing are only logged and finish normally.
     */
    public void handle(OrderStatusChangedEvent event) {
        if (event.payerEmail() == null || event.payerEmail().isBlank()) {
            log.error("Event without e-mail, ignored: order={} status={}", event.orderId(), event.status());
            return;
        }
        if (event.schemaVersion() > OrderStatusChangedEvent.SUPPORTED_SCHEMA_VERSION) {
            // Do not guess the fields of a newer contract: keep it in the DLQ until this service is updated
            throw new IllegalStateException("Unsupported OrderStatusChangedEvent version " + event.schemaVersion()
                    + " (order=" + event.orderId() + ")");
        }

        String status = event.status() == null ? "" : event.status();
        switch (status) {
            case "PAID" -> handlePaid(event);
            case "AWAITING_STOCK" -> sender.send(templates.orderPaidPending(event));
            case "REFUNDED" -> sender.send(templates.orderRefunded(event));
            default -> log.debug("No e-mail for status {} (order={})", status, event.orderId());
        }
    }

    /**
     * E-mails of the admin area (invite, verification, reset, password changed, stock alert).
     * Same retry rules as the orders: provider down = exception = redelivery. The link is never logged.
     */
    public void handleAuthEmail(AuthEmailEvent event) {
        if (event.to() == null || event.to().isBlank() || event.eventId() == null) {
            log.error("Auth e-mail event without recipient or id, ignored: type={}", event.type());
            return;
        }
        if (!"PASSWORD_CHANGED".equals(event.type()) && (event.link() == null || event.link().isBlank())) {
            log.error("Auth e-mail event without link, ignored: id={} type={}", event.eventId(), event.type());
            return;
        }

        Email email = templates.authEmail(event);
        if (email == null) {
            log.warn("Unknown auth e-mail type, ignored: id={} type={}", event.eventId(), event.type());
            return;
        }
        sender.send(email);
        log.info("Auth e-mail sent: id={} type={}", event.eventId(), event.type());
    }

    private void handlePaid(OrderStatusChangedEvent event) {
        // v1 event still in the queue (sent before the upgrade) or no keys: tell the customer the payment was received
        if (event.schemaVersion() < 2 || !event.licensesIssued() || event.licensesOrEmpty().isEmpty()) {
            log.warn("PAID order {} without keys in the event (v{}); sending the 'preparing' e-mail",
                    event.orderId(), event.schemaVersion());
            sender.send(templates.orderPaidPending(event));
            return;
        }

        if (!isComplete(event)) {
            log.error("Order {} says keys were issued, but the event does not have one key per unit. "
                    + "Sending the 'preparing' e-mail; keys stay RESERVED", event.orderId());
            sender.send(templates.orderPaidPending(event));
            return;
        }

        // Decrypted only here, only in memory. A key that does not decrypt throws: retry, then DLQ
        List<DeliveredLicense> licenses = new ArrayList<>();
        for (OrderStatusChangedEvent.License license : event.licensesOrEmpty()) {
            String key = decryptor.decrypt(license.licenseKeyId(), license.algorithm(), license.ciphertext(), license.nonce());
            licenses.add(new DeliveredLicense(license.licenseKeyId(), license.orderItemId(), license.title(), license.unitIndex(), key));
        }

        // Same idempotency key on a retry: if markDelivered fails below, the redelivered event does not send twice
        sender.send(templates.orderPaidWithLicenses(event, licenses));
        storeClient.markDelivered(event.orderId(), licenses.stream().map(DeliveredLicense::licenseKeyId).toList());
        log.info("License keys sent: order={} keys={}", event.orderId(), licenses.size());
    }

    /** One key per unit of every item, no unit twice. */
    static boolean isComplete(OrderStatusChangedEvent event) {
        if (event.itemsOrEmpty().isEmpty()) {
            return false;
        }
        Map<String, List<Integer>> unitsByItem = event.licensesOrEmpty().stream()
                .collect(Collectors.groupingBy(OrderStatusChangedEvent.License::orderItemId,
                        Collectors.mapping(OrderStatusChangedEvent.License::unitIndex, Collectors.toList())));
        if (!unitsByItem.keySet().stream().allMatch(id -> event.itemsOrEmpty().stream().anyMatch(i -> id.equals(i.orderItemId())))) {
            return false;
        }
        return event.itemsOrEmpty().stream().allMatch(item -> {
            List<Integer> units = unitsByItem.getOrDefault(item.orderItemId(), List.of());
            return units.size() == item.quantity() && units.stream().distinct().count() == item.quantity();
        });
    }
}
