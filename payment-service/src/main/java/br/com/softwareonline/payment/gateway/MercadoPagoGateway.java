package br.com.softwareonline.payment.gateway;

import br.com.softwareonline.payment.config.MercadoPagoProperties;
import br.com.softwareonline.payment.dto.OrderSnapshot;
import br.com.softwareonline.payment.exception.PaymentGatewayException;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.client.preference.PreferenceBackUrlsRequest;
import com.mercadopago.client.preference.PreferenceClient;
import com.mercadopago.client.preference.PreferenceItemRequest;
import com.mercadopago.client.preference.PreferencePayerRequest;
import com.mercadopago.client.preference.PreferenceRequest;
import com.mercadopago.exceptions.MPApiException;
import com.mercadopago.exceptions.MPException;
import com.mercadopago.resources.payment.Payment;
import com.mercadopago.resources.preference.Preference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class MercadoPagoGateway implements PaymentGateway {
    private static final Logger log = LoggerFactory.getLogger(MercadoPagoGateway.class);

    public static final String CURRENCY = "BRL";
    static final String WEBHOOK_PATH = "/api/webhooks/mercadopago";

    private final PreferenceClient preferenceClient;
    private final PaymentClient paymentClient;
    private final MercadoPagoProperties properties;

    public MercadoPagoGateway(PreferenceClient preferenceClient,
                              PaymentClient paymentClient,
                              MercadoPagoProperties properties) {
        this.preferenceClient = preferenceClient;
        this.paymentClient = paymentClient;
        this.properties = properties;
    }

    @Override
    public GatewayPreference createPreference(OrderSnapshot order) {
        // Itens e preços vêm do store-service (fonte da verdade), nunca de quem chamou o checkout
        List<PreferenceItemRequest> items = order.items().stream()
                .map(item -> PreferenceItemRequest.builder()
                        .id(item.productId())
                        .title(item.title())
                        .quantity(item.quantity())
                        .currencyId(CURRENCY)
                        .unitPrice(item.unitPrice())
                        .build())
                .toList();

        MercadoPagoProperties.BackUrls back = properties.backUrls();
        PreferenceBackUrlsRequest backUrls = PreferenceBackUrlsRequest.builder()
                .success(back.success())
                .pending(back.pending())
                .failure(back.failure())
                .build();

        var builder = PreferenceRequest.builder()
                .items(items)
                .payer(PreferencePayerRequest.builder().email(order.payerEmail()).build())
                .backUrls(backUrls)
                // É assim que o webhook descobre de qual pedido é o pagamento
                .externalReference(order.orderId())
                .statementDescriptor("SOFTWAREONLINE");

        // O Mercado Pago só aceita auto_return com back_url HTTPS (em dev, com http://localhost, fica manual)
        if (back.success() != null && back.success().startsWith("https://")) {
            builder.autoReturn("approved");
        }

        // Webhook só funciona com URL pública HTTPS (em dev, use ngrok/cloudflared)
        if (properties.publicUrl() != null && !properties.publicUrl().isBlank()) {
            builder.notificationUrl(stripTrailingSlash(properties.publicUrl()) + WEBHOOK_PATH);
        }

        try {
            Preference preference = preferenceClient.create(builder.build());

            return new GatewayPreference(
                    preference.getId(),
                    preference.getInitPoint()
            );
        } catch (MPApiException e) {
            log.error("Mercado Pago recusou a preferência: status={} corpo={}",
                    e.getApiResponse().getStatusCode(), e.getApiResponse().getContent());
            throw new PaymentGatewayException("O Mercado Pago recusou a criação do checkout", e);
        } catch (MPException e) {
            throw new PaymentGatewayException("Falha ao comunicar com o Mercado Pago", e);
        }
    }

    @Override
    public Optional<GatewayPayment> findPayment(long paymentId) {
        try {
            Payment payment = paymentClient.get(paymentId);
            return Optional.of(new GatewayPayment(
                    payment.getId(),
                    payment.getExternalReference(),
                    payment.getStatus(),
                    payment.getStatusDetail(),
                    payment.getTransactionAmount()));
        } catch (MPApiException e) {
            // O botão "Simular notificação" do painel manda um id que não existe: 404 não é erro nosso
            if (e.getApiResponse().getStatusCode() == 404) {
                return Optional.empty();
            }
            log.error("Erro ao consultar pagamento {}: status={} corpo={}",
                    paymentId, e.getApiResponse().getStatusCode(), e.getApiResponse().getContent());
            throw new PaymentGatewayException("Falha ao consultar o pagamento no Mercado Pago", e);
        } catch (MPException e) {
            throw new PaymentGatewayException("Falha ao comunicar com o Mercado Pago", e);
        }
    }

    private static String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
