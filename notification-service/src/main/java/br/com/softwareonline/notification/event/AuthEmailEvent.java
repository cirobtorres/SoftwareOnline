package br.com.softwareonline.notification.event;

import java.util.Map;

/**
 * Event published by the store-service on RabbitMQ (exchange auth.emails).
 * Copy of the record over there: each service has its own, and the contract is the JSON.
 * {@code link} may carry a single-use token: never log it.
 *
 * @param type    ADMIN_INVITE | VERIFY_EMAIL | RESET_PASSWORD | PASSWORD_CHANGED | STOCK_ALERT
 * @param details extra texts (STOCK_ALERT: orderReference, missing). May be null (older events)
 */
public record AuthEmailEvent(
        String eventId,
        String type,
        String to,
        String link,
        String expiresAt,
        String occurredAt,
        Map<String, String> details
) {
    public String detail(String name) {
        return details == null ? null : details.get(name);
    }

    @Override
    public String toString() {
        return "AuthEmailEvent[eventId=" + eventId + ", type=" + type + "]";
    }
}
