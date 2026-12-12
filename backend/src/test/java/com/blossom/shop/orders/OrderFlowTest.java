package com.blossom.shop.orders;

import com.blossom.shop.catalog.DigitalProduct;
import com.blossom.shop.catalog.PhysicalProduct;
import com.blossom.shop.catalog.ProductRepository;
import com.blossom.shop.orders.dto.CreateOrderRequest;
import com.blossom.shop.orders.dto.OrderItemRequest;
import com.blossom.shop.orders.dto.OrderResponse;
import com.blossom.shop.shared.error.ApiException;
import com.blossom.shop.shared.error.ErrorCode;
import com.blossom.shop.shared.error.InsufficientStockException;
import com.blossom.shop.support.TestJwtKeys;
import com.blossom.shop.user.Role;
import com.blossom.shop.user.User;
import com.blossom.shop.user.UserRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class OrderFlowTest {

    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(DockerImageName
                    .parse("docker.io/library/postgres:16-alpine")
                    .asCompatibleSubstituteFor("postgres"));

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        TestJwtKeys.register(registry);
    }

    @AfterAll
    static void stopDatabase() {
        POSTGRES.stop();
    }

    @Autowired
    private OrderService orderService;
    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private IdempotencyKeyRepository idempotencyKeyRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private UserRepository userRepository;

    private Long userId;
    private PhysicalProduct physical;
    private DigitalProduct digital;

    @BeforeEach
    void setUp() {
        idempotencyKeyRepository.deleteAll();
        orderRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.deleteAll();

        User user = new User();
        user.setName("Order User");
        user.setEmail("order.user@example.com");
        user.setPasswordHash("unused");
        user.setRole(Role.USER);
        user.setMustChangePassword(false);
        userId = userRepository.saveAndFlush(user).getId();

        physical = new PhysicalProduct();
        physical.setName("Trail Shoes");
        physical.setDescription("Lightweight trail shoes.");
        physical.setPrice(new BigDecimal("10.00"));
        physical.setCategory("sports");
        physical.setStock(10);
        physical.setWeightKg(new BigDecimal("0.70"));
        physical.setActive(true);
        physical = productRepository.saveAndFlush(physical);

        digital = new DigitalProduct();
        digital.setName("Spring Book");
        digital.setDescription("A digital book.");
        digital.setPrice(new BigDecimal("5.50"));
        digital.setCategory("books");
        digital.setStock(5);
        digital.setDownloadUrl("https://example.com/book.pdf");
        digital.setActive(true);
        digital = productRepository.saveAndFlush(digital);
    }

    @Test
    void createsOrderAndReservesStock() {
        OrderResult result = createOrder(newKey(), 2, 1);

        assertThat(result.replayed()).isFalse();
        assertThat(result.response().status()).isEqualTo(OrderStatus.CREATED);
        assertThat(result.response().total()).isEqualByComparingTo("25.50");
        assertThat(result.response().currency()).isEqualTo("USD");
        assertThat(result.response().items()).hasSize(2);
        assertThat(result.response().items())
                .anySatisfy(item -> {
                    assertThat(item.productId()).isEqualTo(physical.getId());
                    assertThat(item.productName()).isEqualTo("Trail Shoes");
                    assertThat(item.quantity()).isEqualTo(2);
                    assertThat(item.subtotal()).isEqualByComparingTo("20.00");
                });
        assertThat(stockOfPhysical()).isEqualTo(8);
        assertThat(stockOfDigital()).isEqualTo(4);
    }

    @Test
    void replaysIdempotentRequestWithoutChargingStockAgain() {
        String key = newKey();
        OrderResult first = createOrder(key, 2, 1);
        OrderResult replay = createOrder(key, 2, 1);

        assertThat(replay.replayed()).isTrue();
        assertThat(replay.response().id()).isEqualTo(first.response().id());
        assertThat(stockOfPhysical()).isEqualTo(8);
        assertThat(stockOfDigital()).isEqualTo(4);
    }

    @Test
    void rejectsDifferentBodyWithSameIdempotencyKey() {
        String key = newKey();
        createOrder(key, 2, 1);

        assertThatThrownBy(() -> orderService.create(
                userId,
                key,
                new CreateOrderRequest(List.of(
                        new OrderItemRequest(physical.getId(), 1)))))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.IDEMPOTENCY_CONFLICT));

        assertThat(stockOfPhysical()).isEqualTo(8);
    }

    @Test
    void rejectsInsufficientStockWithoutChangingReservedStock() {
        assertThatThrownBy(() -> createOrder(newKey(), 99, 1))
                .isInstanceOfSatisfying(InsufficientStockException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo(ErrorCode.INSUFFICIENT_STOCK);
                    assertThat(exception.getConflicts())
                            .anySatisfy(conflict -> {
                                assertThat(conflict.productId()).isEqualTo(physical.getId());
                                assertThat(conflict.requested()).isEqualTo(99);
                                assertThat(conflict.available()).isEqualTo(10);
                            });
                });

        assertThat(stockOfPhysical()).isEqualTo(10);
        assertThat(stockOfDigital()).isEqualTo(5);
    }

    @Test
    void cancelRestoresStockAndCannotCancelTwice() {
        OrderResult result = createOrder(newKey(), 2, 1);

        OrderResponse cancelled = orderService.cancel(userId, false, result.response().id());

        assertThat(cancelled.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(stockOfPhysical()).isEqualTo(10);
        assertThat(stockOfDigital()).isEqualTo(5);

        assertThatThrownBy(() -> orderService.cancel(userId, false, result.response().id()))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.ORDER_NOT_CANCELLABLE));
    }

    @Test
    void hidesForeignOrderFromOtherUsersButAllowsAdmins() {
        OrderResult result = createOrder(newKey(), 1, 1);
        Long otherUserId = createSecondUser();

        assertThatThrownBy(() -> orderService.get(otherUserId, false, result.response().id()))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.ORDER_NOT_FOUND));

        assertThat(orderService.get(userId, false, result.response().id()).id())
                .isEqualTo(result.response().id());
        assertThat(orderService.get(otherUserId, true, result.response().id()).id())
                .isEqualTo(result.response().id());
    }

    @Test
    void listsOrdersForTheCurrentUser() {
        createOrder(newKey(), 1, 1);
        createOrder(newKey(), 2, 1);

        var page = orderService.getMyOrders(userId, 0, 20);

        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(page.items()).hasSize(2);
    }

    private OrderResult createOrder(String key, int physicalQuantity, int digitalQuantity) {
        return orderService.create(
                userId,
                key,
                new CreateOrderRequest(List.of(
                        new OrderItemRequest(physical.getId(), physicalQuantity),
                        new OrderItemRequest(digital.getId(), digitalQuantity))));
    }

    private Long createSecondUser() {
        User user = new User();
        user.setName("Other User");
        user.setEmail("other.user@example.com");
        user.setPasswordHash("unused");
        user.setRole(Role.USER);
        user.setMustChangePassword(false);
        return userRepository.saveAndFlush(user).getId();
    }

    private int stockOfPhysical() {
        return productRepository.findById(physical.getId()).orElseThrow().getStock();
    }

    private int stockOfDigital() {
        return productRepository.findById(digital.getId()).orElseThrow().getStock();
    }

    private String newKey() {
        return UUID.randomUUID().toString();
    }
}
