package br.com.softwareonline.notification.mail;

/**
 * @param idempotencyKey same key = same e-mail: if RabbitMQ redelivers the event, the provider sends it only once
 */
public record Email(
        String to,
        String subject,
        String html,
        String text,
        String idempotencyKey
) {}
