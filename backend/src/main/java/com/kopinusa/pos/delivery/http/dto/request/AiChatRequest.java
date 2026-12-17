package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AiChatRequest(
        @NotBlank(message = "Prompt is required")
        @Size(max = 1500, message = "Prompt must be at most 1500 characters")
        String prompt,
        String language,
        @Size(max = 10, message = "History must be at most 10 messages")
        List<@Valid ChatHistoryItem> history
) {
    public record ChatHistoryItem(
            @NotBlank String role,
            @NotBlank @Size(max = 2000) String content
    ) {
    }
}
