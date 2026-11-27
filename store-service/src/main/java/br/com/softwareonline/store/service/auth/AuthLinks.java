package br.com.softwareonline.store.service.auth;

import br.com.softwareonline.store.config.AuthProperties;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Links of the auth e-mails (SPEC §5.3), built on DOMAIN. */
@Component
public class AuthLinks {
    private final String base;

    public AuthLinks(AuthProperties properties) {
        String url = properties.frontendUrl() == null ? "" : properties.frontendUrl().trim();
        this.base = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public String verifyEmail(String token) {
        return base + "/admin/validar-email?token=" + encode(token);
    }

    public String resetPassword(String token) {
        return base + "/admin/redefinir-senha?token=" + encode(token);
    }

    public String invite(String token) {
        return base + "/admin/redefinir-senha?token=" + encode(token) + "&tipo=convite";
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
