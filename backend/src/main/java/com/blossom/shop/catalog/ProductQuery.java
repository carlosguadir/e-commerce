package com.blossom.shop.catalog;

import java.math.BigDecimal;

public record ProductQuery(
        String name,
        String category,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        int page,
        int size,
        String sort) {
}
