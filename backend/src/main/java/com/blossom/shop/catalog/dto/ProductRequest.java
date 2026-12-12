package com.blossom.shop.catalog.dto;

import com.blossom.shop.catalog.ProductType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductRequest(
        @NotBlank @Size(min = 2, max = 100) String name,
        @NotBlank @Size(max = 2000) String description,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotBlank @Size(max = 80) String category,
        @NotNull @Min(0) Integer stock,
        @NotNull ProductType type,
        @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal weightKg,
        @Size(max = 500) String downloadUrl,
        @Size(max = 500) String imageUrl,
        Boolean active) {
}
