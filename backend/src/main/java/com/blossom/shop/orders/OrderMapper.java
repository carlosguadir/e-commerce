package com.blossom.shop.orders;

import com.blossom.shop.orders.dto.OrderItemResponse;
import com.blossom.shop.orders.dto.OrderResponse;
import com.blossom.shop.shared.dto.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class OrderMapper {

    public OrderResponse toResponse(Order order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(item -> new OrderItemResponse(
                        item.getProductId(),
                        item.getProductName(),
                        item.getQuantity(),
                        item.getUnitPrice(),
                        item.getSubtotal()))
                .toList();
        return new OrderResponse(
                order.getId(),
                order.getStatus(),
                order.getTotal(),
                order.getCurrency(),
                order.getCreatedAt(),
                items);
    }

    public PageResponse<OrderResponse> toPage(Page<Order> page) {
        return PageResponse.from(page, this::toResponse);
    }
}
