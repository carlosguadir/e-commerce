package com.blossom.shop.shared.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class AccessLogFilter extends OncePerRequestFilter {

    public static final String USER_ID_ATTRIBUTE = AccessLogFilter.class.getName() + ".userId";

    private static final Logger log = LoggerFactory.getLogger("com.blossom.shop.access");
    private static final List<String> MDC_KEYS =
            List.of("event", "method", "path", "status", "durationMs", "userId");
    private static final Pattern CONTROL_CHARACTERS = Pattern.compile("[\\r\\n\\t]");
    private static final int MAX_PATH_LENGTH = 200;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        long startedAt = System.nanoTime();
        try {
            filterChain.doFilter(request, response);
        } finally {
            logRequest(request, response, startedAt);
        }
    }

    private void logRequest(
            HttpServletRequest request,
            HttpServletResponse response,
            long startedAt) {
        try {
            MDC.put("event", "request.completed");
            MDC.put("method", request.getMethod());
            MDC.put("path", requestPath(request));
            MDC.put("status", Integer.toString(response.getStatus()));
            MDC.put("durationMs", Long.toString(
                    Duration.ofNanos(System.nanoTime() - startedAt).toMillis()));
            Object userId = request.getAttribute(USER_ID_ATTRIBUTE);
            if (userId != null) {
                MDC.put("userId", userId.toString());
            }
            log.info("request completed");
        } finally {
            MDC_KEYS.forEach(MDC::remove);
        }
    }

    static String requestPath(HttpServletRequest request) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        String path = pattern != null ? pattern.toString() : request.getRequestURI();
        String sanitized = CONTROL_CHARACTERS.matcher(path).replaceAll("");
        return sanitized.length() > MAX_PATH_LENGTH
                ? sanitized.substring(0, MAX_PATH_LENGTH)
                : sanitized;
    }
}
