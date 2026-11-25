package br.com.softwareonline.store.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Esquema "Bearer JWT" no Swagger UI, usado pelos endpoints /api/admin/**.
 * Se a Fase 1 já declarou um esquema equivalente, aponte BEARER para o nome dele e apague este.
 */
@Configuration
@SecurityScheme(name = OpenApiConfiguration.BEARER, type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfiguration {
    public static final String BEARER = "bearerAuth";
}
