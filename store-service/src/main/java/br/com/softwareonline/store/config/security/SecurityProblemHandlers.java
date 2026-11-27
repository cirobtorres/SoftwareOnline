package br.com.softwareonline.store.config.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Security errors in the project's ProblemDetail format, with "code" (SPEC §6.6 and §6.7):
 * - no token / bad token -> 401 TOKEN_INVALID
 * - only exp failed     -> 401 TOKEN_EXPIRED (the web refreshes and retries once)
 * - revoked             -> 401 TOKEN_REVOKED
 * - valid token without the role -> 404 (does not reveal that the route exists)
 * Bodies are fixed texts (no request data), so they are written without a JSON library.
 */
public final class SecurityProblemHandlers {

    private SecurityProblemHandlers() {}

    public static AuthenticationEntryPoint entryPoint() {
        return (request, response, exception) -> {
            String code = codeOf(exception);
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            write(response, HttpServletResponse.SC_UNAUTHORIZED, "Não autenticado", detailOf(code), code);
        };
    }

    public static AccessDeniedHandler notFound() {
        return (HttpServletRequest request, HttpServletResponse response, AccessDeniedException e) ->
                write(response, HttpServletResponse.SC_NOT_FOUND, "Não encontrado", "Recurso não encontrado.", "NOT_FOUND");
    }

    static String codeOf(AuthenticationException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof RevokedTokenException) {
                return "TOKEN_REVOKED";
            }
            if (cause instanceof JwtValidationException validation) {
                boolean onlyExpired = !validation.getErrors().isEmpty() && validation.getErrors().stream()
                        .allMatch(error -> ExpiryValidator.EXPIRED.equals(error.getDescription()));
                return onlyExpired ? "TOKEN_EXPIRED" : "TOKEN_INVALID";
            }
        }
        return "TOKEN_INVALID";
    }

    private static String detailOf(String code) {
        return switch (code) {
            case "TOKEN_EXPIRED" -> "Sessão expirada.";
            case "TOKEN_REVOKED" -> "Sessão encerrada. Faça login novamente.";
            default -> "Faça login para continuar.";
        };
    }

    private static void write(HttpServletResponse response, int status, String title, String detail, String code) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"" + title + "\",\"status\":" + status
                + ",\"detail\":\"" + detail + "\",\"code\":\"" + code + "\"}");
    }
}
