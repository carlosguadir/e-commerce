package com.blossom.shop.orders;

import com.blossom.shop.orders.dto.CreateOrderRequest;
import com.blossom.shop.orders.dto.OrderResponse;
import com.blossom.shop.shared.dto.PageResponse;
import com.blossom.shop.shared.error.ApiException;
import com.blossom.shop.shared.error.ErrorCode;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    private static final String REPLAYED_HEADER = "Idempotent-Replayed";

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = IDEMPOTENCY_HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request) {
        OrderResult result = service.create(userId(jwt), idempotencyKey, request);
        ResponseEntity.BodyBuilder builder = result.replayed()
                ? ResponseEntity.ok().header(REPLAYED_HEADER, "true")
                : ResponseEntity.status(HttpStatus.CREATED);
        return builder.body(result.response());
    }

    @GetMapping("/me")
    public PageResponse<OrderResponse> myOrders(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.getMyOrders(userId(jwt), page, size);
    }

    @GetMapping("/{id}")
    public OrderResponse get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.get(userId(jwt), isAdmin(jwt), id);
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return service.cancel(userId(jwt), isAdmin(jwt), id);
    }

    private Long userId(Jwt jwt) {
        if (jwt == null) {
            throw new ApiException(ErrorCode.INVALID_TOKEN, "Authentication required");
        }
        try {
            return Long.parseLong(jwt.getSubject());
        } catch (NumberFormatException exception) {
            throw new ApiException(ErrorCode.INVALID_TOKEN, "Invalid token subject");
        }
    }

    private boolean isAdmin(Jwt jwt) {
        return jwt != null && "ADMIN".equals(jwt.getClaimAsString("role"));
    }
}
