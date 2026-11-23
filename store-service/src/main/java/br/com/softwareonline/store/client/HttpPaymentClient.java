package br.com.softwareonline.store.client;

import br.com.softwareonline.store.config.IntegrationProperties;
import br.com.softwareonline.store.exception.OrderNotPayableException;
import br.com.softwareonline.store.exception.PaymentServiceException;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;

@Component
public class HttpPaymentClient implements PaymentClient {

    private record CreatePaymentRequest(String orderId) {}

    private final RestClient restClient;

    public HttpPaymentClient(IntegrationProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        // Criar preferência no Mercado Pago pode demorar alguns segundos
        requestFactory.setReadTimeout(Duration.ofSeconds(20));

        this.restClient = RestClient.builder()
                .baseUrl(properties.paymentUrl())
                .defaultHeader(IntegrationProperties.API_KEY_HEADER, properties.internalApiKey())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public PaymentCheckout createCheckout(String orderId) {
        try {
            PaymentCheckout checkout = restClient.post()
                    .uri("/api/payments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new CreatePaymentRequest(orderId))
                    .retrieve()
                    // 409 = o payment-service já tem pagamento APROVADO para este pedido
                    .onStatus(status -> status.value() == 409, (request, response) -> {
                        throw new OrderNotPayableException("PAID");
                    })
                    .body(PaymentCheckout.class);

            if (checkout == null || checkout.checkoutUrl() == null) {
                throw new PaymentServiceException("Resposta inválida do payment-service", null);
            }
            return checkout;
        } catch (RestClientException e) {
            throw new PaymentServiceException("Não foi possível falar com o payment-service", e);
        }
    }
}
