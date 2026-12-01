package br.com.softwareonline.notification.mail;

import br.com.softwareonline.notification.config.NotificationProperties;
import br.com.softwareonline.notification.event.AuthEmailEvent;
import br.com.softwareonline.notification.event.OrderStatusChangedEvent;
import br.com.softwareonline.notification.license.DeliveredLicense;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Builds the e-mails. Everything that comes from outside (product titles, license keys) goes
 * through esc() before entering the HTML.
 */
@Component
public class EmailTemplates {
    private static final Locale PT_BR = Locale.of("pt", "BR");

    private static final String INK = "#0F1B2D";
    private static final String MUTED = "#5B6B82";
    private static final String LINE = "#D9DFEA";
    private static final String ACCENT = "#2F5BFF";
    private static final String FONT = "Arial,Helvetica,sans-serif";

    private static final String PURCHASE_FOOTER = "Você recebeu este e-mail porque fez uma compra na Software Online.";
    private static final String ADMIN_FOOTER = "E-mail da área administrativa da Software Online. Se você não esperava por ele, ignore-o.";
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", Locale.of("pt", "BR"))
            .withZone(ZoneId.of("America/Sao_Paulo"));

    private final NotificationProperties properties;

    public EmailTemplates(NotificationProperties properties) {
        this.properties = properties;
    }

    /**
     * Payment confirmed and every unit has its license key. The keys arrive already decrypted
     * (only in memory): the Email is marked secret, so its body is never logged.
     */
    public Email orderPaidWithLicenses(OrderStatusChangedEvent event, List<DeliveredLicense> licenses) {
        String ref = shortRef(event);
        String total = money(event.total());
        String url = orderUrl(event);

        StringBuilder html = new StringBuilder();
        html.append(p("Recebemos a confirmação do pagamento do pedido <b>#" + esc(ref) + "</b>, no valor de <b>"
                + esc(total) + "</b>. Suas chaves de licença estão abaixo."));

        StringBuilder text = new StringBuilder();
        text.append("Recebemos a confirmação do pagamento do pedido #").append(ref)
                .append(", no valor de ").append(total).append(".\n\nSuas chaves de licença:\n");

        for (OrderStatusChangedEvent.Item item : event.itemsOrEmpty()) {
            List<DeliveredLicense> keys = licenses.stream()
                    .filter(license -> item.orderItemId() != null && item.orderItemId().equals(license.orderItemId()))
                    .sorted(Comparator.comparingInt(DeliveredLicense::unitIndex))
                    .toList();
            String label = item.quantity() > 1 ? item.title() + " (" + item.quantity() + " licenças)" : item.title();
            html.append("<p style=\"margin:20px 0 6px 0;font-weight:bold;\">").append(esc(label)).append("</p>");
            text.append("\n").append(label).append("\n");

            for (DeliveredLicense license : keys) {
                html.append("<div style=\"background:#F3F5F9;border:1px solid ").append(LINE)
                        .append(";border-radius:8px;padding:10px 12px;margin:4px 0;font-family:Consolas,'Courier New',monospace;")
                        .append("font-size:15px;letter-spacing:0.5px;word-break:break-all;\">")
                        .append(esc(license.key())).append("</div>");
                text.append("  ").append(license.key()).append("\n");
            }
        }

        html.append(p("Guarde este e-mail e não compartilhe suas chaves com ninguém."));
        html.append(button("Ver pedido", url));
        text.append("\nGuarde este e-mail e não compartilhe suas chaves com ninguém.\nVer pedido: ").append(url).append("\n");

        return new Email(
                event.payerEmail(),
                "Pagamento confirmado: suas chaves de licença (pedido #" + ref + ")",
                layout("Pagamento confirmado", "Pagamento confirmado", html.toString()),
                text.toString(),
                "order-paid/" + event.orderId(),
                true);
    }

    /** Payment confirmed, but the keys are not ready (out of stock): do not leave the customer in the dark. */
    public Email orderPaidPending(OrderStatusChangedEvent event) {
        String ref = shortRef(event);
        String url = orderUrl(event);

        String html = p("Recebemos a confirmação do pagamento do pedido <b>#" + esc(ref) + "</b>, no valor de <b>"
                + esc(money(event.total())) + "</b>.")
                + p("Estamos preparando suas chaves de licença. Assim que estiverem prontas, enviaremos por e-mail. "
                + "Se precisar falar conosco, informe o código do pedido: <b>#" + esc(ref) + "</b>.")
                + button("Ver pedido", url);

        String text = "Recebemos a confirmação do pagamento do pedido #" + ref + ", no valor de " + money(event.total()) + ".\n\n"
                + "Estamos preparando suas chaves de licença. Assim que estiverem prontas, enviaremos por e-mail. "
                + "Se precisar falar conosco, informe o código do pedido: #" + ref + ".\n\nVer pedido: " + url + "\n";

        return new Email(
                event.payerEmail(),
                "Pagamento confirmado: estamos preparando sua licença (pedido #" + ref + ")",
                layout("Pagamento confirmado", "Pagamento confirmado", html),
                text,
                "order-paid-pending/" + event.orderId());
    }

    public Email orderRefunded(OrderStatusChangedEvent event) {
        String ref = shortRef(event);
        String url = orderUrl(event);

        String html = p("O pagamento do pedido <b>#" + esc(ref) + "</b>, no valor de <b>" + esc(money(event.total()))
                + "</b>, foi estornado ou contestado.")
                + p("O valor volta para a forma de pagamento usada, no prazo do seu banco ou do Mercado Pago.")
                + button("Ver pedido", url);

        String text = "O pagamento do pedido #" + ref + ", no valor de " + money(event.total()) + ", foi estornado ou contestado.\n\n"
                + "O valor volta para a forma de pagamento usada, no prazo do seu banco ou do Mercado Pago.\n\nVer pedido: " + url + "\n";

        return new Email(
                event.payerEmail(),
                "Pedido #" + ref + " estornado",
                layout("Pedido estornado", "Pedido estornado", html),
                text,
                "order-refunded/" + event.orderId());
    }

    // ---------------------------------------------------------------- admin auth e-mails

    /**
     * E-mails of the admin area (store-service auth.emails). Idempotency key = event id, so a
     * redelivered event is sent once. Returns null for an unknown type.
     */
    public Email authEmail(AuthEmailEvent event) {
        String until = expiresText(event.expiresAt());
        return switch (event.type() == null ? "" : event.type()) {
            case "ADMIN_INVITE" -> auth(event,
                    "Convite para o painel da Software Online",
                    "Você foi convidado",
                    p("Você foi convidado para administrar a Software Online. Crie sua senha para acessar o painel.")
                            + button("Criar senha", event.link())
                            + p("O link vale até " + esc(until) + " e só pode ser usado uma vez."),
                    "Você foi convidado para administrar a Software Online.\n\nCrie sua senha: " + event.link()
                            + "\n\nO link vale até " + until + " e só pode ser usado uma vez.\n");
            case "VERIFY_EMAIL" -> auth(event,
                    "Confirme seu e-mail",
                    "Confirme seu e-mail",
                    p("Confirme o e-mail da sua conta no painel da Software Online.")
                            + button("Confirmar e-mail", event.link())
                            + p("O link vale até " + esc(until) + " e só pode ser usado uma vez."),
                    "Confirme o e-mail da sua conta no painel da Software Online: " + event.link()
                            + "\n\nO link vale até " + until + " e só pode ser usado uma vez.\n");
            case "RESET_PASSWORD" -> auth(event,
                    "Redefinição de senha",
                    "Redefinir senha",
                    p("Recebemos um pedido para redefinir a senha da sua conta no painel.")
                            + button("Criar nova senha", event.link())
                            + p("O link vale até " + esc(until) + " e só pode ser usado uma vez. "
                            + "Se você não pediu, ignore este e-mail: sua senha continua a mesma."),
                    "Recebemos um pedido para redefinir a senha da sua conta no painel.\n\nCrie uma nova senha: " + event.link()
                            + "\n\nO link vale até " + until + " e só pode ser usado uma vez. "
                            + "Se você não pediu, ignore este e-mail: sua senha continua a mesma.\n");
            case "PASSWORD_CHANGED" -> auth(event,
                    "Sua senha foi alterada",
                    "Senha alterada",
                    p("A senha da sua conta no painel da Software Online foi alterada, e as sessões abertas foram encerradas.")
                            + p("Se não foi você, redefina a senha agora pela opção \"Esqueci minha senha\" na tela de login "
                            + "e avise os outros administradores."),
                    "A senha da sua conta no painel da Software Online foi alterada, e as sessões abertas foram encerradas.\n\n"
                            + "Se não foi você, redefina a senha agora pela opção \"Esqueci minha senha\" na tela de login "
                            + "e avise os outros administradores.\n");
            case "STOCK_ALERT" -> {
                String reference = event.detail("orderReference") == null ? "" : event.detail("orderReference");
                String missing = event.detail("missing") == null ? "" : event.detail("missing");
                yield auth(event,
                        "Pedido #" + reference + " aguardando chaves de licença",
                        "Estoque de chaves esgotado",
                        p("O pagamento do pedido <b>#" + esc(reference) + "</b> foi confirmado, mas faltam chaves de licença "
                                + "para entregá-lo.")
                                + p("Faltando: <b>" + esc(missing) + "</b>.")
                                + p("Importe novas chaves do produto: o pedido é atendido automaticamente, e o cliente recebe "
                                + "as chaves por e-mail.")
                                + button("Importar chaves", event.link()),
                        "O pagamento do pedido #" + reference + " foi confirmado, mas faltam chaves de licença para entregá-lo.\n\n"
                                + "Faltando: " + missing + ".\n\n"
                                + "Importe novas chaves do produto: o pedido é atendido automaticamente, e o cliente recebe "
                                + "as chaves por e-mail.\n\nImportar chaves: " + event.link() + "\n");
            }
            default -> null;
        };
    }

    private Email auth(AuthEmailEvent event, String subject, String heading, String html, String text) {
        return new Email(event.to(), subject, layout(subject, heading, html, ADMIN_FOOTER), text, "auth/" + event.eventId());
    }

    private static String expiresText(String iso) {
        if (iso == null) {
            return "";
        }
        try {
            return WHEN.format(Instant.parse(iso)) + " (horário de Brasília)";
        } catch (DateTimeParseException e) {
            return iso;
        }
    }

    // ---------------------------------------------------------------- helpers

    private String layout(String preheader, String heading, String bodyHtml) {
        return layout(preheader, heading, bodyHtml, PURCHASE_FOOTER);
    }

    private String layout(String preheader, String heading, String bodyHtml, String footer) {
        return "<!doctype html><html lang=\"pt-BR\"><head><meta charset=\"utf-8\"><title>" + esc(heading) + "</title></head>"
                + "<body style=\"margin:0;padding:0;background:#EEF1F6;\">"
                + "<span style=\"display:none;max-height:0;overflow:hidden;opacity:0;\">" + esc(preheader) + "</span>"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:#EEF1F6;padding:24px 12px;\">"
                + "<tr><td align=\"center\">"
                + "<table role=\"presentation\" width=\"560\" cellpadding=\"0\" cellspacing=\"0\" style=\"max-width:560px;width:100%;"
                + "background:#FFFFFF;border:1px solid " + LINE + ";border-radius:12px;\">"
                + "<tr><td style=\"padding:28px 32px 4px 32px;font-family:" + FONT + ";font-size:14px;color:" + MUTED + ";\">Software Online</td></tr>"
                + "<tr><td style=\"padding:0 32px;font-family:" + FONT + ";font-size:22px;font-weight:bold;color:" + INK + ";\">" + esc(heading) + "</td></tr>"
                + "<tr><td style=\"padding:12px 32px 32px 32px;font-family:" + FONT + ";font-size:15px;line-height:1.6;color:" + INK + ";\">"
                + bodyHtml
                + "</td></tr></table>"
                + "<p style=\"font-family:" + FONT + ";font-size:12px;color:" + MUTED + ";margin:16px 0 0 0;\">"
                + esc(footer) + "</p>"
                + "</td></tr></table></body></html>";
    }

    private static String p(String html) {
        return "<p style=\"margin:12px 0;\">" + html + "</p>";
    }

    private static String button(String label, String url) {
        return "<p style=\"margin:24px 0 0 0;\"><a href=\"" + esc(url) + "\" style=\"display:inline-block;background:" + ACCENT
                + ";color:#FFFFFF;text-decoration:none;font-weight:bold;padding:12px 20px;border-radius:8px;\">"
                + esc(label) + "</a></p>";
    }

    private String orderUrl(OrderStatusChangedEvent event) {
        String base = properties.frontendUrl();
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/pedido?token=" + event.publicToken();
    }

    /** Short code the customer can quote: first 8 characters of the public token. */
    private static String shortRef(OrderStatusChangedEvent event) {
        String token = event.publicToken() == null ? "" : event.publicToken();
        return token.substring(0, Math.min(8, token.length())).toUpperCase(Locale.ROOT);
    }

    private static String money(BigDecimal value) {
        // NumberFormat is not thread-safe: one instance per call
        return NumberFormat.getCurrencyInstance(PT_BR).format(value == null ? BigDecimal.ZERO : value);
    }

    private static String esc(String value) {
        return HtmlUtils.htmlEscape(value == null ? "" : value);
    }
}
