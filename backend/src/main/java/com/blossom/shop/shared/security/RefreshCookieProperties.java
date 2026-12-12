package com.blossom.shop.shared.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security.refresh-cookie")
public record RefreshCookieProperties(boolean secure) {
}
