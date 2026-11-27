package br.com.softwareonline.store.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Published on RabbitMQ (exchange auth.emails), consumed by the notification-service.
 * {@code link} carries the single-use token (short-lived); never a password or a hash.
 * Never log the link.
 *
 * @param eventId idempotency key of the e-mail (same event redelivered = sent once)
 * @param type    ADMIN_INVITE | VERIFY_EMAIL | RESET_PASSWORD | PASSWORD_CHANGED
 * @param link    null for PASSWORD_CHANGED
 */
public record AuthEmailEvent(
        String eventId,
        String type,
        String to,
        String link,
        String expiresAt,
        String occurredAt
) {
    public enum Type { ADMIN_INVITE, VERIFY_EMAIL, RESET_PASSWORD, PASSWORD_CHANGED }

    public static AuthEmailEvent of(Type type, String to, String link, Instant expiresAt, Instant now) {
        return new AuthEmailEvent(
                UUID.randomUUID().toString(),
                type.name(),
                to,
                link,
                expiresAt == null ? null : expiresAt.toString(),
                now.toString());
    }

    @Override
    public String toString() {
        return "AuthEmailEvent[eventId=" + eventId + ", type=" + type + "]";
    }
}
