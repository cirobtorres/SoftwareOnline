package br.com.softwareonline.store.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param paymentUrl     endereço base do payment-service (ex.: http://payment:8080)
 * @param internalApiKey chave compartilhada entre store e payment para chamadas entre serviços
 */
@ConfigurationProperties(prefix = "integration")
public record IntegrationProperties(
        String paymentUrl,
        String internalApiKey
) {
    public static final String API_KEY_HEADER = "X-Internal-Api-Key";
}
