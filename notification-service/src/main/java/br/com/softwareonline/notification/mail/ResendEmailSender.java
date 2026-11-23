package br.com.softwareonline.notification.mail;

import br.com.softwareonline.notification.exception.EmailDeliveryException;
import com.resend.Resend;
import com.resend.core.exception.ResendException;
import com.resend.core.net.RequestOptions;
import com.resend.services.emails.model.CreateEmailOptions;
import com.resend.services.emails.model.CreateEmailResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ResendEmailSender implements EmailSender {
    private static final Logger log = LoggerFactory.getLogger(ResendEmailSender.class);

    private final Resend resend;
    private final String from;

    public ResendEmailSender(Resend resend, String from) {
        this.resend = resend;
        this.from = from;
    }

    @Override
    public void send(Email email) {
        CreateEmailOptions params = CreateEmailOptions.builder()
                .from(from)
                .to(email.to())
                .subject(email.subject())
                .html(email.html())
                .text(email.text())
                .build();

        // Resend ignores a second request with the same key (valid for 24h): redelivered events do not duplicate e-mails
        RequestOptions options = RequestOptions.builder()
                .setIdempotencyKey(email.idempotencyKey())
                .build();

        try {
            CreateEmailResponse response = resend.emails().send(params, options);
            log.info("E-mail sent: id={} key={}", response.getId(), email.idempotencyKey());
        } catch (ResendException e) {
            throw new EmailDeliveryException("Resend failed to send " + email.idempotencyKey(), e);
        }
    }
}
