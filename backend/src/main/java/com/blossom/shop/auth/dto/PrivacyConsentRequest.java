package com.blossom.shop.auth.dto;

import jakarta.validation.constraints.NotNull;

public record PrivacyConsentRequest(@NotNull Boolean accepted) {
}
