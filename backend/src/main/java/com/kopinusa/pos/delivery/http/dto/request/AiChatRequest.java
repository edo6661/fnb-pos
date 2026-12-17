package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AiChatRequest(
        @NotBlank(message = "Prompt is required")
        @Size(max = 1500, message = "Prompt must be at most 1500 characters")
        String prompt,
        String language
) {
}
