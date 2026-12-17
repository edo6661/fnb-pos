package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AiPromoDiscountRequest(
        @NotBlank(message = "actionKey is required")
        String actionKey,
        @NotNull(message = "productId is required")
        UUID productId,
        @Min(value = 1, message = "discountPercent must be at least 1")
        @Max(value = 50, message = "discountPercent must be at most 50")
        int discountPercent,
        String reason
) {
}
