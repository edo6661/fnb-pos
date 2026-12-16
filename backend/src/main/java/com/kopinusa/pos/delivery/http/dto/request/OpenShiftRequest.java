package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record OpenShiftRequest(
        @NotNull(message = "Opening cash is required")
        @Min(value = 0, message = "Opening cash must be at least 0")
        Long openingCash,
        String notes
) {
}
