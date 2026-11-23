package br.com.softwareonline.payment.service;

import br.com.softwareonline.payment.gateway.PaymentGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class WebhookService {
    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);

    private final PaymentGateway gateway;
    private final PaymentUpdateService updateService;

    public WebhookService(PaymentGateway gateway, PaymentUpdateService updateService) {
        this.gateway = gateway;
        this.updateService = updateService;
    }

    // O webhook só avisa "algo mudou no pagamento X". O estado real vem sempre da API do
    // Mercado Pago (fonte da verdade), então webhooks atrasados ou repetidos não causam estrago.
    public void handle(String type, String dataId) {
        if (!"payment".equals(type)) {
            log.debug("Webhook ignorado: tipo={}", type);
            return;
        }

        long paymentId;
        try {
            paymentId = Long.parseLong(dataId);
        } catch (NumberFormatException | NullPointerException e) {
            log.warn("Webhook de pagamento com data.id inválido: {}", dataId);
            return;
        }

        gateway.findPayment(paymentId).ifPresentOrElse(
                updateService::apply,
                () -> log.warn("Pagamento {} não encontrado no Mercado Pago", paymentId));
    }
}
