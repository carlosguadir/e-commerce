package com.blossom.shop.orders.dto;

import com.blossom.shop.orders.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        OrderStatus status,
        BigDecimal total,
        String currency,
        Instant createdAt,
        List<OrderItemResponse> items) {
}
