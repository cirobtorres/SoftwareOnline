package br.com.softwareonline.store.event;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Published on RabbitMQ (exchange auth.emails), consumed by the notification-service: e-mails
 * of the admin area. {@code link} may carry a single-use token (short-lived); never a password,
 * a hash or a license key. Never log the link.
 *
 * @param eventId idempotency key of the e-mail (same event redelivered = sent once)
 * @param type    ADMIN_INVITE | VERIFY_EMAIL | RESET_PASSWORD | PASSWORD_CHANGED | STOCK_ALERT
 * @param link    null for PASSWORD_CHANGED
 * @param details extra texts of the e-mail (STOCK_ALERT: orderReference, missing). Optional, may be null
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
    public enum Type { ADMIN_INVITE, VERIFY_EMAIL, RESET_PASSWORD, PASSWORD_CHANGED, STOCK_ALERT }

    public static AuthEmailEvent of(Type type, String to, String link, Instant expiresAt, Instant now) {
        return of(type, to, link, expiresAt, now, Map.of());
    }

    public static AuthEmailEvent of(Type type, String to, String link, Instant expiresAt, Instant now, Map<String, String> details) {
        return new AuthEmailEvent(
                UUID.randomUUID().toString(),
                type.name(),
                to,
                link,
                expiresAt == null ? null : expiresAt.toString(),
                now.toString(),
                details);
    }

    @Override
    public String toString() {
        return "AuthEmailEvent[eventId=" + eventId + ", type=" + type + "]";
    }
}
