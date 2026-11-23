package br.com.softwareonline.payment.config;

import br.com.softwareonline.payment.exception.InvalidInternalApiKeyException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Só o store-service pode criar/consultar pagamentos. O webhook do Mercado Pago NÃO passa por aqui
 * (ele tem a própria validação de assinatura).
 */
public class InternalApiKeyInterceptor implements HandlerInterceptor {
    private static final Logger log = LoggerFactory.getLogger(InternalApiKeyInterceptor.class);

    private final byte[] expectedKey;

    public InternalApiKeyInterceptor(String expectedKey) {
        this.expectedKey = expectedKey == null ? new byte[0] : expectedKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String received = request.getHeader(IntegrationProperties.API_KEY_HEADER);

        // Sem chave configurada = nunca aceita. isEqual compara em tempo constante
        boolean valid = expectedKey.length > 0
                && received != null
                && MessageDigest.isEqual(expectedKey, received.getBytes(StandardCharsets.UTF_8));

        if (!valid) {
            log.warn("Internal call rejected: {} {}", request.getMethod(), request.getRequestURI());
            throw new InvalidInternalApiKeyException();
        }
        return true;
    }
}
