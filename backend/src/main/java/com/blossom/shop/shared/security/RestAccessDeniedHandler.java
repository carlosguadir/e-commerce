package com.blossom.shop.shared.security;

import com.blossom.shop.shared.error.ApiProblemFactory;
import com.blossom.shop.shared.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final ApiProblemFactory problems;

    public RestAccessDeniedHandler(ApiProblemFactory problems) {
        this.problems = problems;
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException) throws IOException {
        problems.write(response, ErrorCode.FORBIDDEN, "Access denied");
    }
}
