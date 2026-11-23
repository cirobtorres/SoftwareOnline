package br.com.softwareonline.notification.mail;

/** Exit point to the e-mail provider (Resend). */
public interface EmailSender {

    /** @throws br.com.softwareonline.notification.exception.EmailDeliveryException if the provider fails */
    void send(Email email);
}
