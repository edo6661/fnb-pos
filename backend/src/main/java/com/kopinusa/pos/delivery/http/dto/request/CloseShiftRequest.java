package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CloseShiftRequest(
        @NotNull(message = "Actual cash is required")
        @Min(value = 0, message = "Actual cash must be at least 0")
        Long actualCash,
        String notes
) {
}
