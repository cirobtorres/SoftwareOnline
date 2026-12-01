package br.com.softwareonline.notification.mail;

import br.com.softwareonline.notification.config.NotificationProperties;
import br.com.softwareonline.notification.event.AuthEmailEvent;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthEmailTemplatesTest {

    final EmailTemplates templates = new EmailTemplates(
            new NotificationProperties("Software Online <no-reply@exemplo.com>", "http://localhost:3000", "http://store", "key", "", null));

    @Test
    void inviteCarriesTheLinkAndTheDeadlineInBrasiliaTime() {
        Email email = templates.authEmail(new AuthEmailEvent("ev-1", "ADMIN_INVITE", "novo@exemplo.com",
                "http://localhost:3000/admin/redefinir-senha?token=abc&tipo=convite", "2026-11-26T15:00:00Z", "2026-11-24T15:00:00Z", null));

        assertThat(email.to()).isEqualTo("novo@exemplo.com");
        assertThat(email.idempotencyKey()).isEqualTo("auth/ev-1");
        assertThat(email.text()).contains("token=abc&tipo=convite").contains("26/11/2026 às 12:00");
        assertThat(email.html()).contains("token=abc&amp;tipo=convite"); // escaped in the HTML
        // esc() writes accents as HTML entities: "área" is "&aacute;rea" in the HTML
        assertThat(email.html()).contains("&aacute;rea administrativa").doesNotContain("fez uma compra");
        assertThat(email.text()).doesNotContain("fez uma compra");
    }

    @Test
    void everyTypeHasAnEmailAndUnknownTypesHaveNone() {
        for (String type : new String[]{"VERIFY_EMAIL", "RESET_PASSWORD"}) {
            assertThat(templates.authEmail(new AuthEmailEvent("ev", type, "a@x.com", "http://l/x?token=t", "2026-11-24T15:15:00Z", null, null)))
                    .isNotNull();
        }
        Email changed = templates.authEmail(new AuthEmailEvent("ev", "PASSWORD_CHANGED", "a@x.com", null, null, null, null));
        assertThat(changed.subject()).isEqualTo("Sua senha foi alterada");

        assertThat(templates.authEmail(new AuthEmailEvent("ev", "OTHER", "a@x.com", null, null, null, null))).isNull();
    }
}
