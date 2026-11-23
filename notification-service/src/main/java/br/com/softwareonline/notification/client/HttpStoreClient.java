package br.com.softwareonline.notification.client;

import br.com.softwareonline.notification.config.NotificationProperties;
import br.com.softwareonline.notification.dto.OrderLicenses;
import br.com.softwareonline.notification.exception.StoreUnavailableException;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;

@Component
public class HttpStoreClient implements StoreClient {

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
    public Optional<OrderLicenses> findLicenses(String orderId) {
        try {
            return restClient.get()
                    .uri("/internal/orders/{orderId}/licenses", orderId)
                    .exchange((request, response) -> {
                        int status = response.getStatusCode().value();
                        // 404 = unknown order, 409 = order not paid (e.g. refunded meanwhile): nothing to deliver
                        if (status == 404 || status == 409) {
                            return Optional.<OrderLicenses>empty();
                        }
                        if (response.getStatusCode().isError()) {
                            throw new StoreUnavailableException("store-service answered " + status, null);
                        }
                        return Optional.ofNullable(response.bodyTo(OrderLicenses.class));
                    });
        } catch (RestClientException e) {
            throw new StoreUnavailableException("Could not reach the store-service", e);
        }
    }
}
