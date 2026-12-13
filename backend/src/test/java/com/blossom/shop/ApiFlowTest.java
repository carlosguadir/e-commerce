package com.blossom.shop;

import com.blossom.shop.auth.RefreshToken;
import com.blossom.shop.auth.RefreshTokenCleanupJob;
import com.blossom.shop.auth.RefreshTokenRepository;
import com.blossom.shop.support.TestJwtKeys;
import com.blossom.shop.user.Role;
import com.blossom.shop.user.User;
import com.blossom.shop.user.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ApiFlowTest {

    private static final String ORIGIN = "http://localhost:5173";
    private static final String PASSWORD = "Secret12345!";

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
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;
    @Autowired
    private RefreshTokenCleanupJob refreshTokenCleanupJob;

    @BeforeEach
    void resetDatabase() {
        jdbcTemplate.execute("""
                TRUNCATE TABLE refresh_tokens, idempotency_keys, order_items,
                orders, products, users RESTART IDENTITY CASCADE
                """);
    }

    @Test
    void completesRegistrationSessionAndRefreshLifecycle() throws Exception {
        MvcResult registered = register("ada@example.com");
        Cookie firstCookie = registered.getResponse().getCookie("refresh_token");
        String accessToken = read(registered, "$.accessToken");

        assertThat(accessToken).isNotBlank();
        assertThat(firstCookie).isNotNull();
        assertThat(firstCookie.isHttpOnly()).isTrue();
        assertThat(firstCookie.getPath()).isEqualTo("/api/auth");

        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.role").value("USER"));

        MvcResult refreshed = mvc.perform(post("/api/auth/refresh")
                        .cookie(firstCookie)
                        .header(HttpHeaders.ORIGIN, ORIGIN))
                .andExpect(status().isOk())
                .andReturn();
        Cookie secondCookie = refreshed.getResponse().getCookie("refresh_token");
        assertThat(secondCookie.getValue()).isNotEqualTo(firstCookie.getValue());

        mvc.perform(post("/api/auth/refresh")
                        .cookie(firstCookie)
                        .header(HttpHeaders.ORIGIN, ORIGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REUSED"));

        mvc.perform(post("/api/auth/refresh")
                        .cookie(secondCookie)
                        .header(HttpHeaders.ORIGIN, ORIGIN))
                .andExpect(status().isUnauthorized());

        String newAccessToken = login("ada@example.com", PASSWORD);
        mvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, bearer(newAccessToken))
                        .cookie(loginCookie("ada@example.com", PASSWORD)))
                .andExpect(status().isNoContent());
    }

    @Test
    void changePasswordRevokesSessionsAndRequiresCurrentPassword() throws Exception {
        MvcResult registered = register("grace@example.com");
        Cookie cookie = registered.getResponse().getCookie("refresh_token");
        String token = read(registered, "$.accessToken");

        mvc.perform(post("/api/auth/change-password")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "currentPassword", "wrong-password",
                                "newPassword", "BrandNew12345!"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        mvc.perform(post("/api/auth/change-password")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "currentPassword", PASSWORD,
                                "newPassword", "BrandNew12345!"))))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "grace@example.com", "password", PASSWORD))))
                .andExpect(status().isUnauthorized());

        login("grace@example.com", "BrandNew12345!");

        mvc.perform(post("/api/auth/refresh")
                        .cookie(cookie)
                        .header(HttpHeaders.ORIGIN, ORIGIN))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void forcesFlaggedUsersToChangeTheirPasswordBeforeUsingTheApi() throws Exception {
        createUser("flagged@example.com", Role.ADMIN, true);
        String flaggedToken = login("flagged@example.com", PASSWORD);

        mvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(flaggedToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        mvc.perform(get("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, bearer(flaggedToken)))
                .andExpect(status().isOk());

        mvc.perform(get("/api/orders/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(flaggedToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));

        mvc.perform(post("/api/auth/change-password")
                        .header(HttpHeaders.AUTHORIZATION, bearer(flaggedToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "currentPassword", PASSWORD,
                                "newPassword", "BrandNew12345!"))))
                .andExpect(status().isNoContent());

        String updatedToken = login("flagged@example.com", "BrandNew12345!");
        mvc.perform(get("/api/orders/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(updatedToken)))
                .andExpect(status().isOk());
    }

    @Test
    void storesAndRevokesPrivacyConsent() throws Exception {
        MvcResult registered = register("privacy@example.com");
        String token = read(registered, "$.accessToken");

        mvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.privacyConsent").value(true));

        mvc.perform(put("/api/auth/privacy-consent")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("accepted", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.privacyConsent").value(false));

        mvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.privacyConsent").value(false));

        mvc.perform(put("/api/auth/privacy-consent")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("accepted", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.privacyConsent").value(true));
    }

    @Test
    void rejectsMalformedAndExpiredAccessTokens() throws Exception {
        mvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());

        mvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(TestJwtKeys.expiredAccessToken())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void ignoresClientControlledAuthorizationAndMoneyFields() throws Exception {
        Map<String, Object> registration = new LinkedHashMap<>(Map.of(
                "name", "Mass Assignment",
                "email", "mass@example.com",
                "password", PASSWORD,
                "acceptedPrivacyPolicy", true));
        registration.put("role", "ADMIN");
        registration.put("mustChangePassword", true);
        registration.put("privacyConsent", true);

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(registration)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.user.mustChangePassword").value(false));

        createAdmin("admin@example.com");
        String admin = login("admin@example.com", PASSWORD);
        long productId = createPhysicalProduct(admin, "Trail Shoes", "sports", "10.00", 5);
        String token = login("mass@example.com", PASSWORD);

        Map<String, Object> item = new LinkedHashMap<>(Map.of(
                "productId", productId,
                "quantity", 1));
        item.put("unitPrice", "0.01");
        item.put("productName", "Hacked name");

        Map<String, Object> order = new LinkedHashMap<>(Map.of(
                "items", java.util.List.of(item)));
        order.put("total", "0.01");
        order.put("status", "PAID");
        order.put("currency", "EUR");

        mvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(order)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.total").value(10.00))
                .andExpect(jsonPath("$.items[0].productName").value("Trail Shoes"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(10.00));
    }

    @Test
    void refreshRequiresTheConfiguredOrigin() throws Exception {
        MvcResult registered = register("origin@example.com");
        Cookie cookie = registered.getResponse().getCookie("refresh_token");

        mvc.perform(post("/api/auth/refresh").cookie(cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mvc.perform(post("/api/auth/refresh")
                        .cookie(cookie)
                        .header(HttpHeaders.ORIGIN, "https://evil.example"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/auth/refresh")
                        .cookie(cookie)
                        .header(HttpHeaders.ORIGIN, ORIGIN))
                .andExpect(status().isOk());
    }

    @Test
    void reportsErrorsAsProblemDetailsWithCorrelationId() throws Exception {
        register("errors@example.com");

        mvc.perform(post("/api/auth/register")
                        .header("X-Correlation-Id", "corr-12345678")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody("errors@example.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.correlationId").value("corr-12345678"))
                .andExpect(header().string("X-Correlation-Id", "corr-12345678"));

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "name", "Short Password",
                                "email", "short@example.com",
                                "password", "short"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors").isNotEmpty());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "email", "errors@example.com", "password", "not-the-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        mvc.perform(get("/api/orders/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());

        mvc.perform(get("/api/products/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));

        mvc.perform(get("/api/products").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mvc.perform(get("/api/products").param("sort", "password"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SORT_NOT_ALLOWED"));
    }

    @Test
    void enforcesAdminProductCrudAndPublicVisibility() throws Exception {
        createAdmin("admin@example.com");
        String admin = login("admin@example.com", PASSWORD);
        long productId = createPhysicalProduct(admin, "Trail Shoes", "sports", "119.99", 10);

        mvc.perform(put("/api/products/{id}", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(digitalProductBody("Trail Shoes", "books", "119.99", 10))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PRODUCT_TYPE_IMMUTABLE"));

        mvc.perform(put("/api/products/{id}", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(physicalProductBody("Trail Shoes 2", "sports", "99.99", 8))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Trail Shoes 2"))
                .andExpect(jsonPath("$.version").value(1));

        mvc.perform(get("/api/products")
                        .param("name", "Trail")
                        .param("category", "sports")
                        .param("minPrice", "50")
                        .param("maxPrice", "150")
                        .param("sort", "-price")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Trail Shoes 2"));

        mvc.perform(get("/api/products/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasItem("sports")));

        mvc.perform(get("/api/products/{id}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(productId));

        mvc.perform(delete("/api/products/{id}", productId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/products/{id}", productId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));

        mvc.perform(get("/api/products").param("includeInactive", "true")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].active").value(false));

        String user = registerAndGetToken("shopper@example.com");
        mvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(physicalProductBody("Forbidden", "sports", "10.00", 1))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mvc.perform(get("/api/products").param("includeInactive", "true")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "name", "Invalid Physical",
                                "description", "Missing weight",
                                "price", "10.00",
                                "category", "sports",
                                "stock", 1,
                                "type", "PHYSICAL"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void runsOrderFlowThroughHttpWithIdempotencyAndCancellation() throws Exception {
        createAdmin("admin@example.com");
        String admin = login("admin@example.com", PASSWORD);
        long productId = createPhysicalProduct(admin, "Trail Shoes", "sports", "10.00", 5);
        String user = registerAndGetToken("buyer@example.com");
        String other = registerAndGetToken("other@example.com");

        String key = UUID.randomUUID().toString();
        String orderBody = json(orderBody(productId, 2));

        mvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REQUIRED"));

        MvcResult created = mvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.total").value(20.00))
                .andReturn();
        long orderId = ((Number) read(created, "$.id")).longValue();

        mvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.id").value(orderId));

        mvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(orderBody(productId, 1))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));

        mvc.perform(get("/api/orders/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(orderId));

        mvc.perform(get("/api/orders/{id}", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].subtotal").value(20.00));

        mvc.perform(get("/api/orders/{id}", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk());

        mvc.perform(get("/api/orders/{id}", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(other)))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/orders/{id}", 999_999)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));

        mvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(orderBody(productId, 99))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
                .andExpect(jsonPath("$.conflicts[0].available").value(3));

        mvc.perform(post("/api/orders/{id}/cancel", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(other)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));

        mvc.perform(post("/api/orders/{id}/cancel", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mvc.perform(post("/api/orders/{id}/cancel", orderId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_CANCELLABLE"));
    }

    @Test
    void exposesSecurityHeadersCorrelationAndPublicJwks() throws Exception {
        MvcResult result = mvc.perform(get("/api/products")
                        .header("X-Correlation-Id", "corr-12345678"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", "corr-12345678"))
                .andExpect(header().string(
                        "Content-Security-Policy", containsString("default-src 'none'")))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string(
                        "Permissions-Policy", containsString("camera=()")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andReturn();

        assertThat(result.getResponse().getContentType()).contains("application/json");

        mvc.perform(head("/api/products"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        mvc.perform(get("/api/products").secure(true))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Strict-Transport-Security", containsString("max-age=31536000")));

        MvcResult invalidCorrelation = mvc.perform(get("/api/products")
                        .header("X-Correlation-Id", "invalid value"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", not("invalid value")))
                .andReturn();
        assertThat(invalidCorrelation.getResponse().getHeader("X-Correlation-Id"))
                .matches("[0-9a-f-]{36}");

        mvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kid").value("test-kid"))
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }

    @Test
    void purgesOnlyExpiredRefreshTokens() {
        User user = new User();
        user.setName("Cleanup User");
        user.setEmail("cleanup@example.com");
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setRole(Role.USER);
        userRepository.save(user);

        Instant now = Instant.now();
        RefreshToken expired = refreshToken(user, "a".repeat(64), now.minusSeconds(60));
        expired.setRevokedAt(now.minusSeconds(30));
        refreshTokenRepository.save(expired);
        refreshTokenRepository.save(
                refreshToken(user, "b".repeat(64), now.plusSeconds(3600)));

        refreshTokenCleanupJob.deleteExpiredTokens();

        assertThat(refreshTokenRepository.findAll())
                .singleElement()
                .extracting(RefreshToken::getTokenHash)
                .isEqualTo("b".repeat(64));
    }

    private RefreshToken refreshToken(User user, String hash, Instant expiresAt) {
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setFamilyId(UUID.randomUUID());
        token.setTokenHash(hash);
        token.setExpiresAt(expiresAt);
        return token;
    }

    private MvcResult register(String email) throws Exception {
        return mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(header().exists("X-Correlation-Id"))
                .andReturn();
    }

    private String registerAndGetToken(String email) throws Exception {
        return read(register(email), "$.accessToken");
    }

    private String registerBody(String email) throws Exception {
        return json(Map.of(
                "name", "Test User",
                "email", email,
                "password", PASSWORD,
                "acceptedPrivacyPolicy", true));
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return read(result, "$.accessToken");
    }

    private Cookie loginCookie(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getCookie("refresh_token");
    }

    private void createAdmin(String email) {
        createUser(email, Role.ADMIN, false);
    }

    private void createUser(String email, Role role, boolean mustChangePassword) {
        User user = new User();
        user.setName(role == Role.ADMIN ? "Admin" : "User");
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setRole(role);
        user.setMustChangePassword(mustChangePassword);
        userRepository.saveAndFlush(user);
    }

    private long createPhysicalProduct(
            String token,
            String name,
            String category,
            String price,
            int stock) throws Exception {
        MvcResult result = mvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(physicalProductBody(name, category, price, stock))))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) read(result, "$.id")).longValue();
    }

    private Map<String, Object> physicalProductBody(
            String name,
            String category,
            String price,
            int stock) {
        Map<String, Object> body = baseProductBody(name, category, price, stock, "PHYSICAL");
        body.put("weightKg", "0.70");
        return body;
    }

    private Map<String, Object> digitalProductBody(
            String name,
            String category,
            String price,
            int stock) {
        Map<String, Object> body = baseProductBody(name, category, price, stock, "DIGITAL");
        body.put("downloadUrl", "https://example.com/book.pdf");
        return body;
    }

    private Map<String, Object> baseProductBody(
            String name,
            String category,
            String price,
            int stock,
            String type) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("description", "A product used by the API flow test.");
        body.put("price", price);
        body.put("category", category);
        body.put("stock", stock);
        body.put("type", type);
        body.put("active", true);
        return body;
    }

    private Map<String, Object> orderBody(long productId, int quantity) {
        return Map.of("items", java.util.List.of(
                Map.of("productId", productId, "quantity", quantity)));
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private <T> T read(MvcResult result, String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), path);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
