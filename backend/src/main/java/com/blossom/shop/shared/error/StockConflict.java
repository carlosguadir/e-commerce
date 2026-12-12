package com.blossom.shop.shared.error;

public record StockConflict(Long productId, int requested, int available) {
}
