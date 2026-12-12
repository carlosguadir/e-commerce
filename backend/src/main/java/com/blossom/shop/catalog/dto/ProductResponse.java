package com.blossom.shop.catalog.dto;

import com.blossom.shop.catalog.ProductType;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        String currency,
        String category,
        int stock,
        ProductType type,
        BigDecimal weightKg,
        String downloadUrl,
        String imageUrl,
        boolean active,
        Long version,
        Instant createdAt,
        Instant updatedAt) {
}
