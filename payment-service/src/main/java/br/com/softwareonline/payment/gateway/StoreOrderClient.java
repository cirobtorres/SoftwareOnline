package br.com.softwareonline.payment.gateway;

import br.com.softwareonline.payment.config.IntegrationProperties;
import br.com.softwareonline.payment.dto.OrderSnapshot;
import br.com.softwareonline.payment.exception.OrderNotFoundException;
import br.com.softwareonline.payment.exception.StoreServiceException;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;

/** Busca o pedido (itens e preços) no store-service: a fonte da verdade do que deve ser cobrado. */
@Component
public class StoreOrderClient implements OrderClient {

    private final RestClient restClient;

    public StoreOrderClient(IntegrationProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(10));

        this.restClient = RestClient.builder()
                .baseUrl(properties.storeUrl())
                .defaultHeader(IntegrationProperties.API_KEY_HEADER, properties.internalApiKey())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public OrderSnapshot findById(String orderId) {
        try {
            OrderSnapshot snapshot = restClient.get()
                    .uri("/internal/orders/{orderId}", orderId)
                    .retrieve()
                    // 400 = orderId que nem UUID é; 404 = UUID que não existe. Para nós, é tudo "pedido inexistente"
                    .onStatus(status -> status.value() == 404 || status.value() == 400, (request, response) -> {
                        throw new OrderNotFoundException(orderId);
                    })
                    .body(OrderSnapshot.class);

            if (snapshot == null) {
                throw new StoreServiceException("Resposta vazia do store-service", null);
            }
            return snapshot;
        } catch (RestClientException e) {
            throw new StoreServiceException("Não foi possível consultar o pedido no store-service", e);
        }
    }
}
