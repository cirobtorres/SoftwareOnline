package br.com.softwareonline.payment.controller;

import br.com.softwareonline.payment.gateway.WebhookSignatureValidator;
import br.com.softwareonline.payment.service.WebhookService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/webhooks")
public class WebhookController {
    private final WebhookSignatureValidator signatureValidator;
    private final WebhookService webhookService;

    public WebhookController(
            WebhookSignatureValidator signatureValidator,
            WebhookService webhookService
    ) {
        this.signatureValidator = signatureValidator;
        this.webhookService = webhookService;
    }

    @PostMapping("/mercadopago")
    public ResponseEntity<Void> mercadoPago(
            @RequestHeader(name = "x-signature", required = false) String signature,
            @RequestHeader(name = "x-request-id", required = false) String requestId,
            @RequestParam(name = "data.id", required = false) String dataId,
            @RequestParam(name = "type", required = false) String type) {
        signatureValidator.validate(signature, requestId, dataId);
        webhookService.handle(type, dataId);
        return ResponseEntity.ok().build();
    }
}
