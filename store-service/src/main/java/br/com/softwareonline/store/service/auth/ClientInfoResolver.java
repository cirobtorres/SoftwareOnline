package br.com.softwareonline.store.service.auth;

import br.com.softwareonline.store.config.AuthProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Pattern;

/**
 * IP and User-Agent of the browser (SPEC §6.4). The admin calls arrive from the web BFF, so the
 * connection IP is the Next server's. X-Forwarded-For is trusted ONLY when the call carries
 * X-Bff-Api-Key = BFF_API_KEY; otherwise anyone could forge it and dodge the rate limit.
 */
@Component
public class ClientInfoResolver {
    public static final String BFF_KEY_HEADER = "X-Bff-Api-Key";
    private static final Pattern IP = Pattern.compile("^[0-9A-Fa-f:.]{2,45}$");
    private static final int MAX_USER_AGENT = 512;

    private final byte[] bffKey;

    public ClientInfoResolver(AuthProperties properties) {
        String key = properties.bffApiKey();
        this.bffKey = key == null ? new byte[0] : key.getBytes(StandardCharsets.UTF_8);
    }

    public ClientInfo resolve(HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        if (fromBff(request.getHeader(BFF_KEY_HEADER))) {
            String forwarded = firstForwarded(request.getHeader("X-Forwarded-For"));
            if (forwarded != null) {
                ip = forwarded;
            }
        }

        String userAgent = request.getHeader("User-Agent");
        if (userAgent != null && userAgent.length() > MAX_USER_AGENT) {
            userAgent = userAgent.substring(0, MAX_USER_AGENT);
        }
        return new ClientInfo(ip, userAgent);
    }

    private boolean fromBff(String received) {
        return bffKey.length > 0
                && received != null
                && MessageDigest.isEqual(bffKey, received.getBytes(StandardCharsets.UTF_8));
    }

    /** Left-most address = the original client (the BFF sets it). */
    private static String firstForwarded(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        String first = header.split(",")[0].trim();
        return IP.matcher(first).matches() ? first : null;
    }
}
