package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TableRequest(
        @NotBlank(message = "Table code is required")
        @Size(max = 32, message = "Table code must be at most 32 characters")
        String code,

        @NotBlank(message = "Table name is required")
        @Size(max = 64, message = "Table name must be at most 64 characters")
        String name,

        @Min(value = 1, message = "Capacity must be at least 1")
        Integer capacity,

        Boolean active
) {
}
