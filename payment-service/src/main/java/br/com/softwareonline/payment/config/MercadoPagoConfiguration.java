package br.com.softwareonline.payment.config;

import br.com.softwareonline.payment.gateway.WebhookSignatureValidator;
import com.mercadopago.MercadoPagoConfig;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.client.preference.PreferenceClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MercadoPagoConfiguration {
    private static final Logger log = LoggerFactory.getLogger(MercadoPagoConfiguration.class);

    public MercadoPagoConfiguration(MercadoPagoProperties properties) {
        if (isBlank(properties.accessToken())) {
            log.warn("MP_ACCESS_TOKEN empty: calls to Mercado Pago will not be set");
        } else {
            MercadoPagoConfig.setAccessToken(properties.accessToken());
        }
    }

    @Bean
    public PreferenceClient preferenceClient() {
        return new PreferenceClient();
    }

    @Bean
    public PaymentClient paymentClient() {
        return new PaymentClient();
    }

    @Bean
    public WebhookSignatureValidator webhookSignatureValidator(MercadoPagoProperties properties) {
        if (isBlank(properties.webhookSecret())) {
            log.warn("MP_WEBHOOK_SECRET empty: all webhooks will be rejected");
        }
        return new WebhookSignatureValidator(properties.webhookSecret());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
