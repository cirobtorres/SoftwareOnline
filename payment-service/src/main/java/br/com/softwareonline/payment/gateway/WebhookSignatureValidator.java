package br.com.softwareonline.payment.gateway;

import br.com.softwareonline.payment.exception.InvalidWebhookSignatureException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Confere o header x-signature do Mercado Pago.
 * Formato: "ts=1700000000,v1=<hmac-sha256 em hex>".
 * O HMAC é calculado sobre: "id:{data.id};request-id:{x-request-id};ts:{ts};"
 */
public class WebhookSignatureValidator {
    private static final Logger log = LoggerFactory.getLogger(WebhookSignatureValidator.class);
    private static final String HMAC_SHA256 = "HmacSHA256";
    private final byte[] secret;

    public WebhookSignatureValidator(String secret) {
        this.secret = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
    }

    public void validate(String xSignature, String xRequestId, String dataId) {
        // No secret = refuses (do never accept)
        if (secret.length == 0) {
            throw reject("Webhook secret not configured");
        }
        if (xSignature == null || xSignature.isBlank()) {
            throw reject("Header x-signature missing");
        }

        String ts = null;
        String v1 = null;

        for (String part : xSignature.split(",")) {
            String[] keyValue = part.trim().split("=", 2);
            if (keyValue.length != 2) {
                continue;
            }
            switch (keyValue[0].trim()) {
                case "ts" -> ts = keyValue[1].trim();
                case "v1" -> v1 = keyValue[1].trim();
                default -> { }
            }
        }
        if (ts == null || v1 == null) {
            throw reject("x-signature is missing 'ts' and/or 'v1'");
        }

        StringBuilder manifest = new StringBuilder();

        if (dataId != null && !dataId.isBlank()) {
            manifest.append("id:").append(dataId.toLowerCase(Locale.ROOT)).append(';');
        }
        if (xRequestId != null && !xRequestId.isBlank()) {
            manifest.append("request-id:").append(xRequestId).append(';');
        }
        manifest.append("ts:").append(ts).append(';');

        String expected = hmacHex(manifest.toString());

        boolean valid = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                v1.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
        if (!valid) {
            throw reject("Signature doesn't match");
        }
    }

    private String hmacHex(String message) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret, HMAC_SHA256));
            return HexFormat.of().formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 indisponível", e);
        }
    }

    private InvalidWebhookSignatureException reject(String reason) {
        log.warn("Webhook rejected: {}", reason);
        return new InvalidWebhookSignatureException();
    }
}
