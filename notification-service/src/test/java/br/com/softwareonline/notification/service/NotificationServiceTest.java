package br.com.softwareonline.notification.service;

import br.com.softwareonline.notification.client.StoreClient;
import br.com.softwareonline.notification.config.NotificationProperties;
import br.com.softwareonline.notification.event.AuthEmailEvent;
import br.com.softwareonline.notification.event.OrderStatusChangedEvent;
import br.com.softwareonline.notification.exception.EmailDeliveryException;
import br.com.softwareonline.notification.license.LicenseDecryptionException;
import br.com.softwareonline.notification.license.LicenseKeyDecryptor;
import br.com.softwareonline.notification.license.TestLicenseEncryption;
import br.com.softwareonline.notification.mail.Email;
import br.com.softwareonline.notification.mail.EmailSender;
import br.com.softwareonline.notification.mail.EmailTemplates;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class NotificationServiceTest {

    final String aesKey = TestLicenseEncryption.randomBase64Key();
    final StoreClient store = mock(StoreClient.class);
    final EmailSender sender = mock(EmailSender.class);
    final EmailTemplates templates = new EmailTemplates(
            new NotificationProperties("Loja <no-reply@exemplo.com>", "http://localhost:3000", "http://store", "key", "", aesKey));
    final NotificationService service = new NotificationService(store, templates, sender, LicenseKeyDecryptor.fromBase64(aesKey));

    private OrderStatusChangedEvent event(int version, String status, List<OrderStatusChangedEvent.License> licenses) {
        return new OrderStatusChangedEvent(version, "order-1", "abcdef12-0000-0000-0000-000000000000", status,
                "cliente@exemplo.com", new BigDecimal("20.00"), "PAID".equals(status) && !licenses.isEmpty(),
                List.of(new OrderStatusChangedEvent.Item("item-1", "AutoCAD", 2)), licenses, "2026-11-27T12:00:00Z");
    }

    private Email sentEmail() {
        ArgumentCaptor<Email> captor = ArgumentCaptor.forClass(Email.class);
        verify(sender).send(captor.capture());
        return captor.getValue();
    }

    @Test
    void paidV2DecryptsSendsTheKeysAndThenMarksThemDelivered() {
        var first = TestLicenseEncryption.license(aesKey, "item-1", 1, "KEY-AAAA-0001");
        var second = TestLicenseEncryption.license(aesKey, "item-1", 2, "KEY-AAAA-0002");

        service.handle(event(2, "PAID", List.of(second, first)));

        Email email = sentEmail();
        assertThat(email.secret()).isTrue();
        assertThat(email.text()).contains("KEY-AAAA-0001").contains("KEY-AAAA-0002");
        assertThat(email.text().indexOf("0001")).isLessThan(email.text().indexOf("0002")); // by unit
        assertThat(email.idempotencyKey()).isEqualTo("order-paid/order-1");
        assertThat(email.toString()).doesNotContain("KEY-AAAA");
        verify(store).markDelivered("order-1", List.of(second.licenseKeyId(), first.licenseKeyId()));
    }

    @Test
    void aFailedSendNeverMarksTheKeysAsDelivered() {
        doThrow(new EmailDeliveryException("Resend down", null)).when(sender).send(any());
        var events = event(2, "PAID", List.of(
                TestLicenseEncryption.license(aesKey, "item-1", 1, "KEY-AAAA-0001"),
                TestLicenseEncryption.license(aesKey, "item-1", 2, "KEY-AAAA-0002")));

        assertThatThrownBy(() -> service.handle(events)).isInstanceOf(EmailDeliveryException.class);
        verify(store, never()).markDelivered(anyString(), anyCollection());
    }

    @Test
    void aKeyThatDoesNotDecryptGoesToRetryWithoutSendingAnything() {
        String otherAesKey = TestLicenseEncryption.randomBase64Key();
        var events = event(2, "PAID", List.of(
                TestLicenseEncryption.license(aesKey, "item-1", 1, "KEY-AAAA-0001"),
                TestLicenseEncryption.license(otherAesKey, "item-1", 2, "KEY-AAAA-0002")));

        assertThatThrownBy(() -> service.handle(events))
                .isInstanceOf(LicenseDecryptionException.class)
                .hasMessageNotContaining("KEY-AAAA");
        verify(sender, never()).send(any());
        verify(store, never()).markDelivered(anyString(), anyCollection());
    }

    @Test
    void awaitingStockAndOldV1EventsGetThePendingEmail() {
        service.handle(event(2, "AWAITING_STOCK", List.of()));
        assertThat(sentEmail().subject()).contains("estamos preparando");

        EmailSender v1Sender = mock(EmailSender.class);
        new NotificationService(store, templates, v1Sender, LicenseKeyDecryptor.fromBase64(aesKey))
                .handle(new OrderStatusChangedEvent(0, "order-1", "abcdef12", "PAID", "cliente@exemplo.com",
                        BigDecimal.TEN, true, List.of(new OrderStatusChangedEvent.Item(null, "AutoCAD", 1)), null, null));
        ArgumentCaptor<Email> captor = ArgumentCaptor.forClass(Email.class);
        verify(v1Sender).send(captor.capture());
        assertThat(captor.getValue().secret()).isFalse();
        verify(store, never()).markDelivered(anyString(), anyCollection());
    }

    @Test
    void incompleteKeysAreNotSentAsIfComplete() {
        service.handle(event(2, "PAID", List.of(TestLicenseEncryption.license(aesKey, "item-1", 1, "KEY-AAAA-0001"))));

        Email email = sentEmail();
        assertThat(email.text()).doesNotContain("KEY-AAAA");
        verify(store, never()).markDelivered(anyString(), anyCollection());
    }

    @Test
    void aNewerContractIsNotGuessed() {
        assertThatThrownBy(() -> service.handle(event(3, "PAID", List.of()))).isInstanceOf(IllegalStateException.class);
        verify(sender, never()).send(any());
    }

    @Test
    void stockAlertGoesToTheAdminWithTheMissingUnits() {
        service.handleAuthEmail(new AuthEmailEvent("ev-1", "STOCK_ALERT", "admin@exemplo.com", "http://localhost:3000/admin/chaves",
                null, "2026-11-27T12:00:00Z", Map.of("orderReference", "ABCDEF12", "missing", "AutoCAD: 1")));

        Email email = sentEmail();
        assertThat(email.to()).isEqualTo("admin@exemplo.com");
        assertThat(email.subject()).contains("ABCDEF12");
        assertThat(email.text()).contains("AutoCAD: 1").contains("/admin/chaves");
        assertThat(email.idempotencyKey()).isEqualTo("auth/ev-1");
    }
}
