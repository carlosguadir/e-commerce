package com.blossom.shop.shared.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.security.SecurityProperties;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.regex.Pattern;

/**
 * Runs after the Spring Security filter chain, so the authenticated subject is
 * available. The numeric user id is added to the MDC and to the request so the
 * access log can include it after the security context has been cleared.
 */
@Component
@Order(SecurityProperties.DEFAULT_FILTER_ORDER + 10)
public class UserIdMdcFilter extends OncePerRequestFilter {

    private static final Pattern NUMERIC_SUBJECT = Pattern.compile("\\d{1,18}");

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String userId = null;
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            String subject = jwtAuthentication.getToken().getSubject();
            if (subject != null && NUMERIC_SUBJECT.matcher(subject).matches()) {
                userId = subject;
                request.setAttribute(AccessLogFilter.USER_ID_ATTRIBUTE, userId);
                MDC.put("userId", userId);
            }
        }
        try {
            filterChain.doFilter(request, response);
        } finally {
            if (userId != null) {
                MDC.remove("userId");
            }
        }
    }
}
