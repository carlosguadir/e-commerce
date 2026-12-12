package com.blossom.shop.auth.dto;

import com.blossom.shop.user.Role;
import com.blossom.shop.user.User;

public record UserResponse(
        Long id,
        String name,
        String email,
        Role role,
        boolean mustChangePassword,
        boolean privacyConsent) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isMustChangePassword(),
                user.getPrivacyConsentAt() != null);
    }
}
