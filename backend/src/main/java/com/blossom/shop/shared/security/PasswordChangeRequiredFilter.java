package com.blossom.shop.shared.security;

import com.blossom.shop.shared.error.ApiProblemFactory;
import com.blossom.shop.shared.error.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.security.SecurityProperties;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * Blocks business API calls while the authenticated user still has the
 * must-change-password flag. Only the endpoints needed to inspect the session,
 * change the password and log out are allowed.
 */
@Component
@Order(SecurityProperties.DEFAULT_FILTER_ORDER + 20)
public class PasswordChangeRequiredFilter extends OncePerRequestFilter {

    private static final Set<String> ALLOWED_PATHS = Set.of(
            "/api/auth/me",
            "/api/auth/refresh",
            "/api/auth/change-password",
            "/api/auth/privacy-consent",
            "/api/auth/logout");

    private final ApiProblemFactory problems;

    public PasswordChangeRequiredFilter(ApiProblemFactory problems) {
        this.problems = problems;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication
                && Boolean.TRUE.equals(jwtAuthentication.getToken().getClaim("mustChangePassword"))
                && request.getRequestURI().startsWith("/api/")
                && !isAllowed(request)) {
            problems.write(
                    response,
                    ErrorCode.PASSWORD_CHANGE_REQUIRED,
                    "Change your password before continuing");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean isAllowed(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (ALLOWED_PATHS.contains(path)) {
            return true;
        }
        boolean read = "GET".equals(request.getMethod()) || "HEAD".equals(request.getMethod());
        return read && (path.equals("/api/products") || path.startsWith("/api/products/"));
    }
}
