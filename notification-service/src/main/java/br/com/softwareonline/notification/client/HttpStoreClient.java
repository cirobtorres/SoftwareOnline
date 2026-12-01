package br.com.softwareonline.notification.client;

import br.com.softwareonline.notification.config.NotificationProperties;
import br.com.softwareonline.notification.exception.StoreUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@Component
public class HttpStoreClient implements StoreClient {
    private static final Logger log = LoggerFactory.getLogger(HttpStoreClient.class);

    private final RestClient restClient;

    public HttpStoreClient(NotificationProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(10));

        this.restClient = RestClient.builder()
                .baseUrl(properties.storeUrl())
                .defaultHeader(NotificationProperties.API_KEY_HEADER, properties.internalApiKey())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public void markDelivered(String orderId, Collection<String> licenseKeyIds) {
        try {
            restClient.post()
                    .uri("/internal/orders/{orderId}/licenses/delivered", orderId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("licenseKeyIds", List.copyOf(licenseKeyIds)))
                    .exchange((request, response) -> {
                        int status = response.getStatusCode().value();
                        // 404 = order gone: the e-mail went out anyway, nothing left to mark
                        if (status == 404) {
                            log.warn("Store does not know order {} anymore; keys not marked as delivered", orderId);
                            return null;
                        }
                        if (response.getStatusCode().isError()) {
                            throw new StoreUnavailableException("store-service answered " + status, null);
                        }
                        return null;
                    });
        } catch (RestClientException e) {
            throw new StoreUnavailableException("Could not reach the store-service", e);
        }
    }
}
