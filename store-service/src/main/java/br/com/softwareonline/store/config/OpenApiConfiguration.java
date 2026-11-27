package br.com.softwareonline.store.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Esquema "Bearer JWT" no Swagger UI, usado pelos endpoints /api/admin/** (único esquema do projeto).
 */
@Configuration
@SecurityScheme(name = OpenApiConfiguration.BEARER, type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfiguration {
    public static final String BEARER = "bearerAuth";
}
