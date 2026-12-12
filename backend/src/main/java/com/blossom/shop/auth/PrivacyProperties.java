package com.blossom.shop.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security.privacy")
public record PrivacyProperties(boolean requireConsent) {
}
