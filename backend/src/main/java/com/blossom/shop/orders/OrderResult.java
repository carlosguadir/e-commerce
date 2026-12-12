package com.blossom.shop.orders;

import com.blossom.shop.orders.dto.OrderResponse;

public record OrderResult(OrderResponse response, boolean replayed) {
}
