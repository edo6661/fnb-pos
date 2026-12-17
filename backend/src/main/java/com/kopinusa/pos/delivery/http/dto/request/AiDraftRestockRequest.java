package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AiDraftRestockRequest(
        @NotBlank(message = "actionKey is required")
        String actionKey,
        UUID branchId,
        @NotNull(message = "productId is required")
        UUID productId,
        @Min(value = 1, message = "qty must be at least 1")
        @Max(value = 1000, message = "qty must be at most 1000")
        int qty,
        String notes
) {
}
