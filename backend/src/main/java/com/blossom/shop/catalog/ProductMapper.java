package com.blossom.shop.catalog;

import com.blossom.shop.catalog.dto.ProductResponse;
import com.blossom.shop.shared.dto.PageResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class ProductMapper {

    private final String currency;

    public ProductMapper(@Value("${app.currency:USD}") String currency) {
        this.currency = currency;
    }

    public ProductResponse toResponse(Product product) {
        BigDecimal weightKg = product instanceof PhysicalProduct physical
                ? physical.getWeightKg()
                : null;
        String downloadUrl = product instanceof DigitalProduct digital
                ? digital.getDownloadUrl()
                : null;
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                currency,
                product.getCategory(),
                product.getStock(),
                product.getType(),
                weightKg,
                downloadUrl,
                product.getImageUrl(),
                product.isActive(),
                product.getVersion(),
                product.getCreatedAt(),
                product.getUpdatedAt());
    }

    public PageResponse<ProductResponse> toPage(Page<Product> page) {
        return PageResponse.from(page, this::toResponse);
    }
}
