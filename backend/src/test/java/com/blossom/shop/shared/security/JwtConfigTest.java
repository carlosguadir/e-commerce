package com.blossom.shop.shared.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.SecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtConfigTest {

    private static final String ISSUER = "blossom-api";
    private static final String AUDIENCE = "blossom-web";

    @TempDir
    Path directory;

    private JwtConfig config;
    private KeyPair primary;
    private KeyPair previous;
    private Path primaryPrivate;
    private Path primaryPublic;
    private Path previousPublic;

    @BeforeEach
    void setUp() throws Exception {
        config = new JwtConfig();
        primary = generateKeyPair();
        previous = generateKeyPair();
        primaryPrivate = writePem("primary-private.pem", "PRIVATE KEY", primary.getPrivate().getEncoded());
        primaryPublic = writePem("primary-public.pem", "PUBLIC KEY", primary.getPublic().getEncoded());
        previousPublic = writePem("previous-public.pem", "PUBLIC KEY", previous.getPublic().getEncoded());
    }

    @Test
    void verifiesTokensSignedWithPrimaryAndPreviousKeys() {
        JwtProperties properties = properties(List.of("previous=" + previousPublic));
        RSAKey primaryKey = config.jwtRsaKey(properties);
        JWKSet jwkSet = config.jwkSet(primaryKey, properties);

        assertThat(jwkSet.getKeys()).hasSize(2);
        assertThat(jwkSet.getKeys()).extracting(key -> key.getKeyID())
                .containsExactly("primary", "previous");
        assertThat(jwkSet.getKeys()).allSatisfy(key -> {
            assertThat(key.isPrivate()).isFalse();
            assertThat(key.getKeyUse()).isEqualTo(KeyUse.SIGNATURE);
        });

        JwtDecoder decoder = config.jwtDecoder(jwkSet, properties);
        Jwt primaryToken = decoder.decode(sign(config.jwtEncoder(primaryKey), "primary", ISSUER, AUDIENCE));
        assertThat(primaryToken.getSubject()).isEqualTo("42");

        Jwt previousToken = decoder.decode(sign(previousEncoder("previous"), "previous", ISSUER, AUDIENCE));
        assertThat(previousToken.getSubject()).isEqualTo("42");
        assertThat(previousToken.getClaimAsString("scope")).isEqualTo("catalog");
    }

    @Test
    void loadsKeysFromInlinePemInsteadOfFiles() throws Exception {
        JwtProperties properties = new JwtProperties(
                ISSUER,
                AUDIENCE,
                "primary",
                "missing-private.pem",
                "missing-public.pem",
                Files.readString(primaryPrivate),
                Files.readString(primaryPublic),
                List.of(),
                Duration.ofMinutes(15),
                Duration.ofDays(7));

        RSAKey key = config.jwtRsaKey(properties);

        assertThat(key.getKeyID()).isEqualTo("primary");
        assertThat(key.isPrivate()).isTrue();
        assertThat(config.jwkSet(key, properties).getKeys()).hasSize(1);
    }

    @Test
    void rejectsTokensSignedWithAnUnknownKey() throws Exception {
        JwtProperties properties = properties(List.of());
        RSAKey primaryKey = config.jwtRsaKey(properties);
        JwtDecoder decoder = config.jwtDecoder(config.jwkSet(primaryKey, properties), properties);

        String token = sign(previousEncoder("unknown"), "unknown", ISSUER, AUDIENCE);

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void ignoresBlankEntriesAndRejectsInvalidRotationConfiguration() {
        JwtProperties blank = properties(List.of("", "  "));
        RSAKey primaryKey = config.jwtRsaKey(blank);
        assertThat(config.jwkSet(primaryKey, blank).getKeys()).hasSize(1);

        assertThatThrownBy(() -> config.jwkSet(primaryKey, properties(List.of("missing-separator"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("kid=path");

        assertThatThrownBy(() -> config.jwkSet(
                        primaryKey, properties(List.of("primary=" + previousPublic))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Duplicate JWT key id");

        assertThatThrownBy(() -> config.jwkSet(
                        primaryKey, properties(List.of("old=" + directory.resolve("missing.pem")))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Unable to load previous JWT public key");
    }

    @Test
    void rejectsUnreadablePrimaryKeys() {
        JwtProperties properties = new JwtProperties(
                ISSUER,
                AUDIENCE,
                "primary",
                directory.resolve("missing-private.pem").toString(),
                primaryPublic.toString(),
                "",
                "",
                List.of(),
                Duration.ofMinutes(15),
                Duration.ofDays(7));

        assertThatThrownBy(() -> config.jwtRsaKey(properties))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Unable to load JWT keys");
    }

    private JwtProperties properties(List<String> previousKeys) {
        return new JwtProperties(
                ISSUER,
                AUDIENCE,
                "primary",
                primaryPrivate.toString(),
                primaryPublic.toString(),
                "",
                "",
                previousKeys,
                Duration.ofMinutes(15),
                Duration.ofDays(7));
    }

    private JwtEncoder previousEncoder(String keyId) {
        RSAKey key = new RSAKey.Builder((RSAPublicKey) previous.getPublic())
                .privateKey(previous.getPrivate())
                .keyID(keyId)
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<SecurityContext>(new JWKSet(key)));
    }

    private String sign(JwtEncoder encoder, String keyId, String issuer, String audience) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(audience))
                .subject("42")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("scope", "catalog")
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(keyId).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static KeyPair generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private Path writePem(String name, String type, byte[] der) throws Exception {
        String body = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(der);
        return Files.writeString(
                directory.resolve(name),
                "-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n");
    }
}
