package com.blossom.shop.shared.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class UserIdMdcFilterTest {

    private final UserIdMdcFilter filter = new UserIdMdcFilter();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    @Test
    void exposesTheNumericSubjectDuringTheRequestAndClearsItAfterwards() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt("42")));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/orders/me");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcInsideChain = new AtomicReference<>();

        FilterChain chain = (servletRequest, servletResponse) ->
                mdcInsideChain.set(MDC.get("userId"));

        filter.doFilter(request, response, chain);

        assertThat(mdcInsideChain).hasValue("42");
        assertThat(request.getAttribute(AccessLogFilter.USER_ID_ATTRIBUTE)).isEqualTo("42");
        assertThat(MDC.get("userId")).isNull();
    }

    @Test
    void ignoresNonNumericSubjects() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt("user-42")));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/orders/me");

        filter.doFilter(request, new MockHttpServletResponse(), (servletRequest, servletResponse) -> {
        });

        assertThat(request.getAttribute(AccessLogFilter.USER_ID_ATTRIBUTE)).isNull();
        assertThat(MDC.get("userId")).isNull();
    }

    @Test
    void ignoresAnonymousRequests() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken(
                        "anonymous", "anonymous", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products");

        filter.doFilter(request, new MockHttpServletResponse(), (servletRequest, servletResponse) -> {
        });

        assertThat(request.getAttribute(AccessLogFilter.USER_ID_ATTRIBUTE)).isNull();
    }

    private Jwt jwt(String subject) {
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(subject)
                .claim("role", "USER")
                .issuedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .expiresAt(Instant.parse("2026-01-01T00:15:00Z"))
                .build();
    }
}
