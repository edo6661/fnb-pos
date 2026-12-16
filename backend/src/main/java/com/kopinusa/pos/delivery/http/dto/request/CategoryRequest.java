package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank(message = "Slug is required")
        @Size(max = 64, message = "Slug must be at most 64 characters")
        String slug,

        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be at most 100 characters")
        String name,

        Integer sortOrder,
        Boolean active
) {
}
