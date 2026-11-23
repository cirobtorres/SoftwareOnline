package br.com.softwareonline.payment.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfiguration implements WebMvcConfigurer {
    private static final Logger log = LoggerFactory.getLogger(WebConfiguration.class);

    private final IntegrationProperties properties;

    public WebConfiguration(IntegrationProperties properties) {
        this.properties = properties;
        if (properties.internalApiKey() == null || properties.internalApiKey().isBlank()) {
            log.warn("INTERNAL_API_KEY empty: all calls to /api/payments will be rejected");
        }
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new InternalApiKeyInterceptor(properties.internalApiKey()))
                .addPathPatterns("/api/payments", "/api/payments/**");
    }
}
