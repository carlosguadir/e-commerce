package com.blossom.shop.auth;

import com.blossom.shop.shared.security.JwtProperties;
import com.blossom.shop.user.Role;
import com.blossom.shop.user.User;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    @Test
    void createsSignedAccessTokenWithExpectedClaims() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        RSAKey rsaKey = new RSAKey.Builder(
                (java.security.interfaces.RSAPublicKey) keyPair.getPublic())
                .privateKey(keyPair.getPrivate())
                .keyID("test-kid")
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .build();

        JwtProperties properties = new JwtProperties(
                "blossom-api",
                "blossom-web",
                "test-kid",
                "unused",
                "unused",
                "",
                "",
                java.util.List.of(),
                Duration.ofMinutes(15),
                Duration.ofDays(7));
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        JwtService service = new JwtService(
                new NimbusJwtEncoder(new ImmutableJWKSet<SecurityContext>(new JWKSet(rsaKey))),
                properties,
                clock);

        User user = new User();
        ReflectionTestUtils.setField(user, "id", 42L);
        user.setRole(Role.ADMIN);

        String token = service.createAccessToken(user);
        SignedJWT signedJWT = SignedJWT.parse(token);

        assertThat(signedJWT.getHeader().getKeyID()).isEqualTo("test-kid");
        assertThat(signedJWT.getJWTClaimsSet().getIssuer()).isEqualTo("blossom-api");
        assertThat(signedJWT.getJWTClaimsSet().getAudience()).containsExactly("blossom-web");
        assertThat(signedJWT.getJWTClaimsSet().getSubject()).isEqualTo("42");
        assertThat(signedJWT.getJWTClaimsSet().getStringClaim("role")).isEqualTo("ADMIN");
        assertThat(signedJWT.getJWTClaimsSet().getBooleanClaim("mustChangePassword")).isFalse();
        assertThat(signedJWT.getJWTClaimsSet().getExpirationTime().toInstant())
                .isEqualTo(Instant.parse("2026-01-01T00:15:00Z"));
        assertThat(signedJWT.getJWTClaimsSet().getJWTID()).isNotBlank();
        assertThat(service.accessTokenTtlSeconds()).isEqualTo(900);
    }
}
