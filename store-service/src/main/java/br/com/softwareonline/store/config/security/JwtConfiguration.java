package br.com.softwareonline.store.config.security;

import br.com.softwareonline.store.config.AuthProperties;
import br.com.softwareonline.store.config.RsaKeys;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.util.Collection;
import java.util.Objects;

/** RS256 key pair (SPEC §6.2): the store signs the access tokens and validates them on every request. */
@Configuration
public class JwtConfiguration {

    @Bean
    public RSAPublicKey jwtPublicKey(AuthProperties properties) {
        return RsaKeys.publicKey(properties.jwt().publicKey());
    }

    @Bean
    public JwtEncoder jwtEncoder(AuthProperties properties, RSAPublicKey jwtPublicKey) {
        return encoder(jwtPublicKey, RsaKeys.privateKey(properties.jwt().privateKey()), properties.jwt().keyId());
    }

    @Bean
    public JwtDecoder jwtDecoder(AuthProperties properties, RSAPublicKey jwtPublicKey, Clock clock) {
        return decoder(jwtPublicKey, properties.jwt().issuer(), properties.jwt().audience(), clock);
    }

    public static JwtEncoder encoder(RSAPublicKey publicKey, RSAPrivateKey privateKey, String keyId) {
        RSAKey.Builder jwk = new RSAKey.Builder(publicKey).privateKey(privateKey);
        if (keyId != null && !keyId.isBlank()) {
            jwk.keyID(keyId);
        }
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk.build())));
    }

    /**
     * Signature (RS256 only), iss, aud, sub/iat present, and exp through {@link ExpiryValidator},
     * which marks the error so the entry point can answer TOKEN_EXPIRED (SPEC §6.6).
     */
    public static JwtDecoder decoder(RSAPublicKey publicKey, String issuer, String audience, Clock clock) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey)
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();

        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                new ExpiryValidator(clock),
                new JwtIssuerValidator(issuer),
                new JwtClaimValidator<Collection<String>>(JwtClaimNames.AUD,
                        aud -> aud != null && aud.contains(audience)),
                new JwtClaimValidator<Object>(JwtClaimNames.SUB, Objects::nonNull),
                new JwtClaimValidator<Object>(JwtClaimNames.IAT, Objects::nonNull));
        decoder.setJwtValidator(validator);
        return decoder;
    }
}
