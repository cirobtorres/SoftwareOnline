package br.com.softwareonline.payment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param storeUrl       endereço base do store-service (ex.: http://store:8080)
 * @param internalApiKey chave compartilhada entre store e payment para chamadas entre serviços
 */
@ConfigurationProperties(prefix = "integration")
public record IntegrationProperties(
        String storeUrl,
        String internalApiKey
) {
    public static final String API_KEY_HEADER = "X-Internal-Api-Key";
}
