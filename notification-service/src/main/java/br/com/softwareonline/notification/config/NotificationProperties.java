package br.com.softwareonline.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param mailFrom       sender, e.g. "Software Online <no-reply@yourdomain.com>"
 * @param frontendUrl    base URL of the web app (used in the "view order" link)
 * @param storeUrl       base URL of the store-service (e.g. http://store:8080)
 * @param internalApiKey key shared with the store-service for service-to-service calls
 * @param resendApiKey   Resend API key; blank means "log the e-mail instead of sending" (development only)
 */
@ConfigurationProperties(prefix = "notification")
public record NotificationProperties(
        String mailFrom,
        String frontendUrl,
        String storeUrl,
        String internalApiKey,
        String resendApiKey
) {
    public static final String API_KEY_HEADER = "X-Internal-Api-Key";
}
