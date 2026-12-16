package com.kopinusa.pos.delivery.http.middleware.security;

import tools.jackson.databind.ObjectMapper;
import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.ErrorDetail;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public RestAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException
    ) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ApiResponse<Void> body = ApiResponse.fail(
                "Authentication required",
                ErrorDetail.of("UNAUTHORIZED", "Valid bearer token is required")
        );
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
