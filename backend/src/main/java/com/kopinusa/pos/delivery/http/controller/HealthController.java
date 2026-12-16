package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.ErrorDetail;
import com.kopinusa.pos.usecase.HealthCheckUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/health")
@Tag(name = "Health", description = "Service & database connectivity health check")
public class HealthController {

    private final HealthCheckUseCase healthCheckUseCase;

    public HealthController(HealthCheckUseCase healthCheckUseCase) {
        this.healthCheckUseCase = healthCheckUseCase;
    }

    @GetMapping
    @Operation(summary = "Check API and database health")
    public ResponseEntity<ApiResponse<HealthCheckUseCase.HealthStatus>> health() {
        HealthCheckUseCase.HealthStatus status = healthCheckUseCase.check();
        if (!"UP".equals(status.database())) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.fail(
                            "Database unavailable",
                            ErrorDetail.of("DATABASE_UNAVAILABLE", "Database connectivity check failed", status)
                    ));
        }
        return ResponseEntity.ok(ApiResponse.ok("Service is healthy", status));
    }
}
