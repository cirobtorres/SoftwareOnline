package br.com.softwareonline.notification.mail;

/**
 * @param idempotencyKey same key = same e-mail: if RabbitMQ redelivers the event, the provider sends it only once
 * @param secret         true when the body carries license keys: the body is never logged (not even in development)
 */
public record Email(
        String to,
        String subject,
        String html,
        String text,
        String idempotencyKey,
        boolean secret
) {
    public Email(String to, String subject, String html, String text, String idempotencyKey) {
        this(to, subject, html, text, idempotencyKey, false);
    }

    @Override
    public String toString() {
        return "Email[to=" + to + ", subject=" + subject + ", key=" + idempotencyKey + "]";
    }
}
