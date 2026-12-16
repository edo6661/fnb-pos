package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record RestockRequest(
        @NotNull UUID productId,
        @Min(1) int qty,
        String notes
) {
}
