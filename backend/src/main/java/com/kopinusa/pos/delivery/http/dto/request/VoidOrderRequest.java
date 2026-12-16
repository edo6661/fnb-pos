package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.constraints.NotBlank;

public record VoidOrderRequest(
        @NotBlank(message = "Supervisor PIN is required")
        String supervisorPin,
        @NotBlank(message = "Void reason is required")
        String voidReason
) {
}
