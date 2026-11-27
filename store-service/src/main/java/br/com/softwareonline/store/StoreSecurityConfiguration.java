package br.com.softwareonline.store;

import br.com.softwareonline.store.config.IntegrationProperties;
import br.com.softwareonline.store.config.InternalApiKeyFilter;
import br.com.softwareonline.store.config.security.RevocationAwareJwtConverter;
import br.com.softwareonline.store.config.security.SecurityProblemHandlers;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;
import java.util.Set;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;

/**
 * Stateless, Bearer-only API (SPEC §6.1). CSRF is off because no route authenticates by cookie:
 * the browser never talks to the admin routes directly, only through the web BFF.
 */
@Configuration
public class StoreSecurityConfiguration {
    /** Admin auth routes that work without an access token (SPEC §6.5). */
    public static final Set<String> PUBLIC_AUTH_PATHS = Set.of(
            "/api/admin/auth/login",
            "/api/admin/auth/refresh",
            "/api/admin/auth/logout",
            "/api/admin/auth/forgot-password",
            "/api/admin/auth/reset-password",
            "/api/admin/auth/accept-invite",
            "/api/admin/auth/verify-email",
            "/api/admin/auth/resend-verification");

    private final List<String> allowedOrigins;

    public StoreSecurityConfiguration(CorsProperties env) {
        this.allowedOrigins = env.allowedOrigins();
    }

    @Bean
    public SecurityFilterChain storeSecurityFilterChain(
            HttpSecurity httpSecurity,
            IntegrationProperties integration,
            JwtDecoder jwtDecoder,
            RevocationAwareJwtConverter jwtConverter,
            @Value("${store-service.api-docs-public:false}") boolean apiDocsPublic
    ) throws Exception {
        AuthenticationEntryPoint entryPoint = SecurityProblemHandlers.entryPoint();
        AccessDeniedHandler notFound = SecurityProblemHandlers.notFound();

        return httpSecurity
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s ->
                        s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                // Calls between services (payment -> store) /internal/** authenticated via shared keys
                .addFilterBefore(new InternalApiKeyFilter(integration.internalApiKey()), AuthorizationFilter.class)
                .oauth2ResourceServer(resource -> resource
                        .bearerTokenResolver(bearerTokenResolver())
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(notFound)
                        .jwt(jwt -> jwt.decoder(jwtDecoder).jwtAuthenticationConverter(jwtConverter)))
                .exceptionHandling(e -> e.authenticationEntryPoint(entryPoint).accessDeniedHandler(notFound))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(GET, "/api/products/**").permitAll()
                            .requestMatchers("/api/carts", "/api/carts/**").permitAll()
                            .requestMatchers(POST, "/api/checkout").permitAll()
                            .requestMatchers(GET, "/api/orders/{publicToken}").permitAll()
                            .requestMatchers(POST, PUBLIC_AUTH_PATHS.toArray(String[]::new)).permitAll()
                            .requestMatchers("/internal/**").hasRole("INTERNAL")
                            .requestMatchers("/actuator/health").permitAll();
                    if (apiDocsPublic) {
                        auth.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll();
                    }
                    // Only the super user invites admins (SPEC §6.7); an ADMIN gets the same 404 as any hidden route
                    auth.requestMatchers("/api/admin/invitations", "/api/admin/invitations/**").hasRole("SUPER_ADMIN")
                            .requestMatchers("/api/admin/**").hasRole("ADMIN")
                            .anyRequest().denyAll();
                })
                .build();
    }

    /**
     * Public auth routes ignore the Authorization header: an expired access token sent along
     * (e.g. on sign-out) must not turn the call into a 401.
     */
    @Bean
    public BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver delegate = new DefaultBearerTokenResolver();
        return (HttpServletRequest request) ->
                PUBLIC_AUTH_PATHS.contains(request.getRequestURI()) ? null : delegate.resolve(request);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration corsConfiguration = new CorsConfiguration();
        corsConfiguration.setAllowedOrigins(allowedOrigins);
        corsConfiguration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        corsConfiguration.setAllowedHeaders(List.of("Authorization", "Cache-Control", "Content-Type"));

        UrlBasedCorsConfigurationSource corsConfigurationSource = new UrlBasedCorsConfigurationSource();
        corsConfigurationSource.registerCorsConfiguration("/**", corsConfiguration);
        return corsConfigurationSource;
    }
}
