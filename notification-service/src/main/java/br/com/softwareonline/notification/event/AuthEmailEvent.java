package br.com.softwareonline.notification.event;

/**
 * Event published by the store-service on RabbitMQ (exchange auth.emails).
 * Copy of the record over there: each service has its own, and the contract is the JSON.
 * {@code link} carries a single-use token: never log it.
 *
 * @param type ADMIN_INVITE | VERIFY_EMAIL | RESET_PASSWORD | PASSWORD_CHANGED
 */
public record AuthEmailEvent(
        String eventId,
        String type,
        String to,
        String link,
        String expiresAt,
        String occurredAt
) {
    @Override
    public String toString() {
        return "AuthEmailEvent[eventId=" + eventId + ", type=" + type + "]";
    }
}
