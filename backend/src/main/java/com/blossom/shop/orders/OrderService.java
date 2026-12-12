package com.blossom.shop.orders;

import com.blossom.shop.catalog.ProductApi;
import com.blossom.shop.catalog.ProductSnapshot;
import com.blossom.shop.orders.dto.CreateOrderRequest;
import com.blossom.shop.orders.dto.OrderResponse;
import com.blossom.shop.shared.dto.PageResponse;
import com.blossom.shop.shared.error.ApiException;
import com.blossom.shop.shared.error.ErrorCode;
import com.blossom.shop.shared.error.InsufficientStockException;
import com.blossom.shop.shared.error.StockConflict;
import com.blossom.shop.user.UserApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class OrderService {

    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(24);
    private static final int MAX_ORDER_LINES = 50;
    private static final int MAX_PAGE_SIZE = 100;

    private final OrderRepository orderRepository;
    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final ProductApi productApi;
    private final UserApi userApi;
    private final OrderMapper mapper;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final String currency;

    public OrderService(
            OrderRepository orderRepository,
            IdempotencyKeyRepository idempotencyKeyRepository,
            ProductApi productApi,
            UserApi userApi,
            OrderMapper mapper,
            TransactionTemplate transactionTemplate,
            Clock clock,
            @Value("${app.currency:USD}") String currency) {
        this.orderRepository = orderRepository;
        this.idempotencyKeyRepository = idempotencyKeyRepository;
        this.productApi = productApi;
        this.userApi = userApi;
        this.mapper = mapper;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
        this.currency = currency;
    }

    public OrderResult create(Long userId, String rawIdempotencyKey, CreateOrderRequest request) {
        String idempotencyKey = canonicalKey(rawIdempotencyKey);
        userApi.requireExists(userId);
        Map<Long, Integer> items = normalizeItems(request);
        String requestHash = hash(items);
        Instant now = Instant.now(clock);

        Optional<IdempotencyKey> existing = idempotencyKeyRepository
                .findByUserIdAndKeyValue(userId, idempotencyKey);
        if (existing.isPresent()) {
            IdempotencyKey record = existing.get();
            if (record.getExpiresAt().isAfter(now)) {
                return replayOrConflict(record, requestHash);
            }
            idempotencyKeyRepository.delete(record);
        }

        try {
            return executeCreate(userId, idempotencyKey, requestHash, items);
        } catch (OptimisticLockingFailureException firstAttempt) {
            try {
                return executeCreate(userId, idempotencyKey, requestHash, items);
            } catch (OptimisticLockingFailureException secondAttempt) {
                throw new ApiException(
                        ErrorCode.CONCURRENT_MODIFICATION,
                        "The order could not be completed due to concurrent changes");
            }
        } catch (DataIntegrityViolationException exception) {
            if (!isIdempotencyViolation(exception)) {
                throw exception;
            }
            return resolveConcurrentRequest(userId, idempotencyKey, requestHash);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getMyOrders(Long userId, int page, int size) {
        validatePaging(page, size);
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Order> orders = orderRepository.findByUserId(userId, pageable);
        if (orders.isEmpty()) {
            return mapper.toPage(orders);
        }
        List<Long> ids = orders.getContent().stream().map(Order::getId).toList();
        Map<Long, Order> byId = new HashMap<>();
        orderRepository.findByIdIn(ids).forEach(order -> byId.put(order.getId(), order));
        List<Order> enriched = ids.stream().map(byId::get).toList();
        Page<Order> enrichedPage = new PageImpl<>(enriched, pageable, orders.getTotalElements());
        return mapper.toPage(enrichedPage);
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long userId, boolean admin, Long orderId) {
        Order order = findOrder(orderId);
        if (!admin && !order.getUserId().equals(userId)) {
            throw new ApiException(ErrorCode.ORDER_NOT_FOUND, "Order not found");
        }
        return mapper.toResponse(order);
    }

    public OrderResponse cancel(Long userId, boolean admin, Long orderId) {
        return transactionTemplate.execute(status -> {
            Order order = findOrder(orderId);
            if (!admin && !order.getUserId().equals(userId)) {
                throw new ApiException(ErrorCode.ORDER_NOT_FOUND, "Order not found");
            }
            if (order.getStatus() != OrderStatus.CREATED) {
                throw new ApiException(
                        ErrorCode.ORDER_NOT_CANCELLABLE,
                        "Only CREATED orders can be cancelled");
            }

            Map<Long, Integer> quantities = new TreeMap<>();
            order.getItems().forEach(item -> quantities.merge(
                    item.getProductId(), item.getQuantity(), Integer::sum));
            productApi.releaseStock(quantities);

            order.setStatus(OrderStatus.CANCELLED);
            Order saved = orderRepository.saveAndFlush(order);
            return mapper.toResponse(saved);
        });
    }

    private OrderResult executeCreate(
            Long userId,
            String idempotencyKey,
            String requestHash,
            Map<Long, Integer> items) {
        return transactionTemplate.execute(status -> {
            Optional<IdempotencyKey> existing = idempotencyKeyRepository
                    .findByUserIdAndKeyValue(userId, idempotencyKey);
            if (existing.isPresent()) {
                return replayOrConflict(existing.get(), requestHash);
            }

            Map<Long, ProductSnapshot> products = new TreeMap<>();
            productApi.findForOrder(items.keySet())
                    .forEach(product -> products.put(product.id(), product));
            if (products.size() != items.size()) {
                throw new ApiException(
                        ErrorCode.PRODUCT_NOT_FOUND, "One or more products do not exist");
            }

            List<StockConflict> conflicts = new ArrayList<>();
            items.forEach((productId, quantity) -> {
                ProductSnapshot product = products.get(productId);
                if (!product.active()) {
                    throw new ApiException(
                            ErrorCode.PRODUCT_INACTIVE, "Product is inactive: " + productId);
                }
                if (product.stock() < quantity) {
                    conflicts.add(new StockConflict(productId, quantity, product.stock()));
                }
            });
            if (!conflicts.isEmpty()) {
                throw new InsufficientStockException(conflicts);
            }

            Order order = new Order();
            order.setUserId(userId);
            order.setStatus(OrderStatus.CREATED);
            order.setCurrency(currency);

            BigDecimal total = BigDecimal.ZERO;
            for (Map.Entry<Long, Integer> entry : items.entrySet()) {
                ProductSnapshot product = products.get(entry.getKey());
                BigDecimal unitPrice = product.price().setScale(2, RoundingMode.HALF_UP);
                BigDecimal subtotal = unitPrice
                        .multiply(BigDecimal.valueOf(entry.getValue()))
                        .setScale(2, RoundingMode.HALF_UP);
                total = total.add(subtotal);

                OrderItem item = new OrderItem();
                item.setProductId(product.id());
                item.setProductName(product.name());
                item.setQuantity(entry.getValue());
                item.setUnitPrice(unitPrice);
                order.addItem(item);
            }
            order.setTotal(total.setScale(2, RoundingMode.HALF_UP));

            productApi.reserveStock(items);
            Order saved = orderRepository.saveAndFlush(order);

            IdempotencyKey record = new IdempotencyKey();
            record.setUserId(userId);
            record.setKeyValue(idempotencyKey);
            record.setRequestHash(requestHash);
            record.setOrderId(saved.getId());
            record.setExpiresAt(Instant.now(clock).plus(IDEMPOTENCY_TTL));
            idempotencyKeyRepository.saveAndFlush(record);

            return new OrderResult(mapper.toResponse(saved), false);
        });
    }

    private OrderResult replayOrConflict(IdempotencyKey record, String requestHash) {
        if (!record.getRequestHash().equals(requestHash)) {
            throw new ApiException(
                    ErrorCode.IDEMPOTENCY_CONFLICT,
                    "The same Idempotency-Key was used with a different request body");
        }
        if (record.getOrderId() == null) {
            throw new ApiException(
                    ErrorCode.IDEMPOTENCY_IN_PROGRESS,
                    "Another request with the same Idempotency-Key is still in progress");
        }
        Order order = orderRepository.findById(record.getOrderId())
                .orElseThrow(() -> new ApiException(
                        ErrorCode.IDEMPOTENCY_IN_PROGRESS,
                        "The original request is still in progress"));
        return new OrderResult(mapper.toResponse(order), true);
    }

    private OrderResult resolveConcurrentRequest(
            Long userId,
            String idempotencyKey,
            String requestHash) {
        for (int attempt = 0; attempt < 10; attempt++) {
            Optional<IdempotencyKey> existing = idempotencyKeyRepository
                    .findByUserIdAndKeyValue(userId, idempotencyKey);
            if (existing.isPresent()) {
                return replayOrConflict(existing.get(), requestHash);
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new ApiException(
                ErrorCode.IDEMPOTENCY_IN_PROGRESS,
                "Another request with the same Idempotency-Key is still in progress");
    }

    private Map<Long, Integer> normalizeItems(CreateOrderRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR, "An order must contain at least one product");
        }

        Map<Long, Integer> merged = new TreeMap<>();
        for (var item : request.items()) {
            if (item == null || item.productId() == null || item.quantity() == null) {
                throw new ApiException(
                        ErrorCode.VALIDATION_ERROR, "Each order item requires productId and quantity");
            }
            merged.merge(item.productId(), item.quantity(), Integer::sum);
        }

        if (merged.size() > MAX_ORDER_LINES) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR, "An order can contain at most 50 lines");
        }
        merged.forEach((productId, quantity) -> {
            if (quantity < 1 || quantity > 99) {
                throw new ApiException(
                        ErrorCode.VALIDATION_ERROR,
                        "Quantity for product " + productId + " must be between 1 and 99");
            }
        });
        return merged;
    }

    private String canonicalKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new ApiException(
                    ErrorCode.IDEMPOTENCY_KEY_REQUIRED,
                    "Idempotency-Key header is required");
        }
        try {
            return UUID.fromString(rawKey.trim()).toString();
        } catch (IllegalArgumentException exception) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR, "Idempotency-Key must be a UUID");
        }
    }

    private String hash(Map<Long, Integer> items) {
        StringBuilder canonical = new StringBuilder();
        items.forEach((productId, quantity) -> {
            if (!canonical.isEmpty()) {
                canonical.append(',');
            }
            canonical.append(productId).append(':').append(quantity);
        });
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private Order findOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new ApiException(ErrorCode.ORDER_NOT_FOUND, "Order not found"));
    }

    private void validatePaging(int page, int size) {
        if (page < 0) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR, "page must be greater than or equal to 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "size must be between 1 and " + MAX_PAGE_SIZE);
        }
    }

    private boolean isIdempotencyViolation(DataIntegrityViolationException exception) {
        String message = exception.getMostSpecificCause().getMessage();
        return message != null && message.contains("uq_idempotency_user_key");
    }
}
