package com.blossom.shop.shared.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Configuration(proxyBeanMethods = false)
public class JwtConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public RSAKey jwtRsaKey(JwtProperties properties) {
        try {
            PrivateKey privateKey = hasText(properties.privateKeyPem())
                    ? readPrivateKey(properties.privateKeyPem())
                    : readPrivateKey(Path.of(properties.privateKeyPath()));
            PublicKey publicKey = hasText(properties.publicKeyPem())
                    ? readPublicKey(properties.publicKeyPem())
                    : readPublicKey(Path.of(properties.publicKeyPath()));
            return new RSAKey.Builder((RSAPublicKey) publicKey)
                    .privateKey(privateKey)
                    .keyID(properties.keyId())
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.RS256)
                    .build();
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to load JWT keys. Check JWT_PRIVATE_KEY_PATH and JWT_PUBLIC_KEY_PATH.",
                    exception);
        }
    }

    @Bean
    public JwtEncoder jwtEncoder(RSAKey rsaKey) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<SecurityContext>(new JWKSet(rsaKey)));
    }

    @Bean
    public JwtDecoder jwtDecoder(JWKSet jwkSet, JwtProperties properties) {
        try {
            JWKSource<SecurityContext> keySource = new ImmutableJWKSet<>(jwkSet);
            DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
            processor.setJWSKeySelector(
                    new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, keySource));
            NimbusJwtDecoder decoder = new NimbusJwtDecoder(processor);
            OAuth2TokenValidator<Jwt> audienceValidator = token -> token.getAudience()
                    .contains(properties.audience())
                    ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(
                            new OAuth2Error("invalid_token", "Invalid audience", null));
            decoder.setJwtValidator(new org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator<>(
                    JwtValidators.createDefaultWithIssuer(properties.issuer()),
                    audienceValidator));
            return decoder;
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to configure the JWT decoder", exception);
        }
    }

    @Bean
    public JWKSet jwkSet(RSAKey jwtRsaKey, JwtProperties properties) {
        List<JWK> keys = new ArrayList<>();
        keys.add(jwtRsaKey.toPublicJWK());
        Set<String> keyIds = new HashSet<>();
        keyIds.add(properties.keyId());
        for (String entry : properties.previousPublicKeys()) {
            if (entry == null || entry.isBlank()) {
                continue;
            }
            int separator = entry.indexOf('=');
            if (separator < 1 || separator == entry.length() - 1) {
                throw new IllegalStateException(
                        "Invalid app.security.jwt.previous-public-keys entry; expected kid=path");
            }
            String keyId = entry.substring(0, separator).trim();
            String path = entry.substring(separator + 1).trim();
            if (!keyIds.add(keyId)) {
                throw new IllegalStateException("Duplicate JWT key id: " + keyId);
            }
            try {
                keys.add(readPublicRsaKey(keyId, Path.of(path)));
            } catch (Exception exception) {
                throw new IllegalStateException(
                        "Unable to load previous JWT public key: " + keyId, exception);
            }
        }
        return new JWKSet(keys);
    }

    private static PrivateKey readPrivateKey(Path path) throws Exception {
        return readPrivateKey(Files.readString(path));
    }

    private static PrivateKey readPrivateKey(String pem) throws Exception {
        byte[] der = Base64.getDecoder().decode(pemBody(pem, "PRIVATE KEY"));
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    private static PublicKey readPublicKey(Path path) throws Exception {
        return readPublicKey(Files.readString(path));
    }

    private static PublicKey readPublicKey(String pem) throws Exception {
        byte[] der = Base64.getDecoder().decode(pemBody(pem, "PUBLIC KEY"));
        return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static RSAKey readPublicRsaKey(String keyId, Path path) throws Exception {
        return new RSAKey.Builder((RSAPublicKey) readPublicKey(path))
                .keyID(keyId)
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .build();
    }

    private static String pemBody(String pem, String type) {
        return pem.replace("-----BEGIN " + type + "-----", "")
                .replace("-----END " + type + "-----", "")
                .replaceAll("\\s", "");
    }
}
