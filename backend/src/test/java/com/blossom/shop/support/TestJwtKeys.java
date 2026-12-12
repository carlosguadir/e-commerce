package com.blossom.shop.support;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

public final class TestJwtKeys {

    private static final Path DIRECTORY;
    private static final KeyPair KEY_PAIR;

    static {
        try {
            DIRECTORY = Files.createTempDirectory("blossom-jwt");
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KEY_PAIR = generator.generateKeyPair();
            writePem(DIRECTORY.resolve("private.pem"), "PRIVATE KEY", KEY_PAIR.getPrivate().getEncoded());
            writePem(DIRECTORY.resolve("public.pem"), "PUBLIC KEY", KEY_PAIR.getPublic().getEncoded());
        } catch (Exception exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private TestJwtKeys() {
    }

    public static void register(DynamicPropertyRegistry registry) {
        registry.add("app.security.jwt.private-key-path",
                () -> DIRECTORY.resolve("private.pem").toString());
        registry.add("app.security.jwt.public-key-path",
                () -> DIRECTORY.resolve("public.pem").toString());
        registry.add("app.security.jwt.key-id", () -> "test-kid");
    }

    public static String expiredAccessToken() {
        RSAKey key = new RSAKey.Builder((RSAPublicKey) KEY_PAIR.getPublic())
                .privateKey(KEY_PAIR.getPrivate())
                .keyID("test-kid")
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .build();
        JwtEncoder encoder = new NimbusJwtEncoder(
                new ImmutableJWKSet<SecurityContext>(new JWKSet(key)));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("blossom-api")
                .audience(List.of("blossom-web"))
                .subject("1")
                .issuedAt(now.minusSeconds(7200))
                .expiresAt(now.minusSeconds(3600))
                .claim("role", "USER")
                .claim("mustChangePassword", false)
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId("test-kid").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static void writePem(Path path, String type, byte[] der) throws IOException {
        String body = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(der);
        Files.writeString(
                path,
                "-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n");
    }
}
