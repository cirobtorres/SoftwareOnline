package br.com.softwareonline.notification.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development only (see MailConfiguration): prints the e-mail in the log instead of sending it,
 * so the whole purchase flow can be tested without a Resend account. An e-mail with license keys
 * ({@link Email#secret()}) has its body omitted: keys never go to the log (SPEC §1).
 */
public class LoggingEmailSender implements EmailSender {
    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    @Override
    public void send(Email email) {
        String body = email.secret()
                ? "[corpo omitido: contém chaves de licença. Configure RESEND_API_KEY para recebê-lo de verdade]"
                : email.text();
        log.info("""
                E-mail NOT sent (RESEND_API_KEY empty). Would be sent:
                key={}
                to={}
                subject={}
                ----------------------------------------
                {}
                ----------------------------------------""",
                email.idempotencyKey(), email.to(), email.subject(), body);
    }
}
