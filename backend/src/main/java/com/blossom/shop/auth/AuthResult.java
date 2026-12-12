package com.blossom.shop.auth;

import com.blossom.shop.auth.dto.UserResponse;

public record AuthResult(
        String accessToken,
        String refreshToken,
        long expiresIn,
        UserResponse user) {
}
