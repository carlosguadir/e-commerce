package com.blossom.shop.shared.security;

import com.blossom.shop.shared.error.ApiException;
import com.blossom.shop.shared.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

@Component
public class RequestOriginValidator {

    private final CorsProperties properties;

    public RequestOriginValidator(CorsProperties properties) {
        this.properties = properties;
    }

    public void requireAllowedOrigin(HttpServletRequest request) {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin == null || !properties.allowedOrigins().contains(origin)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Origin not allowed");
        }
    }
}
