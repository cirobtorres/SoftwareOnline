package br.com.softwareonline.payment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mercadopago")
public record MercadoPagoProperties(
        String accessToken,
        String webhookSecret,
        String publicUrl,
        BackUrls backUrls
) {
    public record BackUrls(
            String success,
            String pending,
            String failure
    ) {}
}
