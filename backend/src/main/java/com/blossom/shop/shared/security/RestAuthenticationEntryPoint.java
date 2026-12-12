package com.blossom.shop.shared.security;

import com.blossom.shop.shared.error.ApiProblemFactory;
import com.blossom.shop.shared.error.ErrorCode;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ApiProblemFactory problems;

    public RestAuthenticationEntryPoint(ApiProblemFactory problems) {
        this.problems = problems;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException) throws IOException, ServletException {
        problems.write(response, ErrorCode.INVALID_TOKEN, "Authentication required");
    }
}
