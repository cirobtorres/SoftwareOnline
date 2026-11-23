package br.com.softwareonline.store.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Autentica as chamadas de outros serviços (hoje só o payment-service) em /internal/**.
 * Chave válida => ganha o papel INTERNAL. Sem chave (ou errada) => segue anônimo e o Spring Security nega.
 *
 * NÃO é um @Component de propósito: o Spring Boot registraria o filtro fora da cadeia de segurança.
 * Ele é criado dentro do StoreSecurityConfiguration.
 */
public class InternalApiKeyFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(InternalApiKeyFilter.class);

    private final byte[] expectedKey;

    public InternalApiKeyFilter(String expectedKey) {
        this.expectedKey = expectedKey == null ? new byte[0] : expectedKey.getBytes(StandardCharsets.UTF_8);
        if (this.expectedKey.length == 0) {
            log.warn("INTERNAL_API_KEY empty: all calls to /internal/** will be rejected");
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/internal/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String received = request.getHeader(IntegrationProperties.API_KEY_HEADER);

        if (isValid(received)) {
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    "internal-service", null, AuthorityUtils.createAuthorityList("ROLE_INTERNAL")));
            SecurityContextHolder.setContext(context);
        } else {
            log.warn("Internal call rejected: {} {}", request.getMethod(), request.getRequestURI());
        }
        filterChain.doFilter(request, response);
    }

    private boolean isValid(String received) {
        // Sem chave configurada = nunca aceita. isEqual compara em tempo constante
        return expectedKey.length > 0
                && received != null
                && MessageDigest.isEqual(expectedKey, received.getBytes(StandardCharsets.UTF_8));
    }
}
