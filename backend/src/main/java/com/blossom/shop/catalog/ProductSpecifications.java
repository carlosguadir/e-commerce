package com.blossom.shop.catalog;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.Locale;

public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    public static Specification<Product> active() {
        return (root, query, builder) -> builder.isTrue(root.get("active"));
    }

    public static Specification<Product> nameContains(String term) {
        return (root, query, builder) -> {
            String pattern = "%" + escapeLike(term.toLowerCase(Locale.ROOT)) + "%";
            return builder.like(builder.lower(root.get("name")), pattern, '\\');
        };
    }

    public static Specification<Product> categoryEquals(String category) {
        return (root, query, builder) -> builder.equal(root.get("category"), category);
    }

    public static Specification<Product> minPrice(BigDecimal minPrice) {
        return (root, query, builder) -> builder.greaterThanOrEqualTo(root.get("price"), minPrice);
    }

    public static Specification<Product> maxPrice(BigDecimal maxPrice) {
        return (root, query, builder) -> builder.lessThanOrEqualTo(root.get("price"), maxPrice);
    }

    private static String escapeLike(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
