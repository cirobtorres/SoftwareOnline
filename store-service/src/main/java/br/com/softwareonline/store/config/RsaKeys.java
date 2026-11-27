package br.com.softwareonline.store.config;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Reads the JWT key pair from configuration (env or Docker secret).
 * Accepted: base64 of DER (the SPEC format), PEM text, or base64 of a PEM file.
 */
public final class RsaKeys {

    private RsaKeys() {}

    public static RSAPrivateKey privateKey(String value) {
        try {
            return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der(value, "JWT_PRIVATE_KEY")));
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("JWT_PRIVATE_KEY inválida (esperado base64 de DER PKCS#8)", e);
        }
    }

    public static RSAPublicKey publicKey(String value) {
        try {
            return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der(value, "JWT_PUBLIC_KEY")));
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("JWT_PUBLIC_KEY inválida (esperado base64 de DER X.509/SPKI)", e);
        }
    }

    static byte[] der(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " não definida (ver .env.example)");
        }
        byte[] decoded = Base64.getMimeDecoder().decode(stripPem(value));
        String asText = new String(decoded, StandardCharsets.US_ASCII);
        // base64 of a PEM file: decode once more
        return asText.startsWith("-----BEGIN") ? Base64.getMimeDecoder().decode(stripPem(asText)) : decoded;
    }

    private static String stripPem(String value) {
        return value.replaceAll("-----(BEGIN|END)[^-]*-----", "").replaceAll("\\s", "");
    }
}
