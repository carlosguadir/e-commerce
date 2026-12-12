package com.blossom.shop.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.math.BigDecimal;

@Entity
@DiscriminatorValue("PHYSICAL")
public class PhysicalProduct extends Product {

    @Column(name = "weight_kg", precision = 10, scale = 2)
    private BigDecimal weightKg;

    public BigDecimal getWeightKg() {
        return weightKg;
    }

    public void setWeightKg(BigDecimal weightKg) {
        this.weightKg = weightKg;
    }

    @Override
    public ProductType getType() {
        return ProductType.PHYSICAL;
    }
}
