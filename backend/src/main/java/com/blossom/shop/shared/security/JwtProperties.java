package com.blossom.shop.shared.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(
        String issuer,
        String audience,
        String keyId,
        String privateKeyPath,
        String publicKeyPath,
        String privateKeyPem,
        String publicKeyPem,
        List<String> previousPublicKeys,
        Duration accessTokenTtl,
        Duration refreshTokenTtl) {
}
