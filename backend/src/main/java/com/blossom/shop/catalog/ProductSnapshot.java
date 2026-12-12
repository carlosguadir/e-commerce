package com.blossom.shop.catalog;

import java.math.BigDecimal;

public record ProductSnapshot(
        Long id,
        String name,
        BigDecimal price,
        boolean active,
        int stock) {

    public static ProductSnapshot from(Product product) {
        return new ProductSnapshot(
                product.getId(),
                product.getName(),
                product.getPrice(),
                product.isActive(),
                product.getStock());
    }
}
