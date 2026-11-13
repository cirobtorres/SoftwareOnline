package br.com.softwareonline.store;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "store-service.cors")
public record CorsProperties(
        List<String> allowedOrigins
) {}
