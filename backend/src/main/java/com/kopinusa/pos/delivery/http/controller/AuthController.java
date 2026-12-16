package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.request.DemoLoginRequest;
import com.kopinusa.pos.delivery.http.dto.request.LoginRequest;
import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.AuthTokenResponse;
import com.kopinusa.pos.delivery.http.dto.response.UserResponse;
import com.kopinusa.pos.delivery.http.middleware.security.AuthenticatedUser;
import com.kopinusa.pos.delivery.http.middleware.security.JwtTokenProvider;
import com.kopinusa.pos.usecase.auth.AuthUseCase;
import com.kopinusa.pos.usecase.auth.AuthUseCase.AuthUserResult;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthUseCase authUseCase;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthController(AuthUseCase authUseCase, JwtTokenProvider jwtTokenProvider) {
        this.authUseCase = authUseCase;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @PostMapping("/login")
    public ApiResponse<AuthTokenResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthUserResult result = authUseCase.login(request.username(), request.password());
        String token = jwtTokenProvider.generateToken(result.user());
        return ApiResponse.ok("Login successful", new AuthTokenResponse(
                token,
                "Bearer",
                UserResponse.from(result.user(), result.assignedBranch())
        ));
    }

    @PostMapping("/demo-login")
    public ApiResponse<AuthTokenResponse> demoLogin(@Valid @RequestBody DemoLoginRequest request) {
        AuthUserResult result = authUseCase.demoLogin(request.role(), request.username());
        String token = jwtTokenProvider.generateToken(result.user());
        return ApiResponse.ok("Demo login successful", new AuthTokenResponse(
                token,
                "Bearer",
                UserResponse.from(result.user(), result.assignedBranch())
        ));
    }

    @GetMapping("/me")
    public ApiResponse<UserResponse> me(@AuthenticationPrincipal AuthenticatedUser principal) {
        AuthUserResult result = authUseCase.getCurrentUser(principal.userId());
        return ApiResponse.ok("Authenticated user", UserResponse.from(result.user(), result.assignedBranch()));
    }
}
