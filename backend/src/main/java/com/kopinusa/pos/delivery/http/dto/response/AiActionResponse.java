package com.kopinusa.pos.delivery.http.dto.response;

public record AiActionResponse(
        String actionKey,
        String type,
        boolean alreadyApplied,
        String message,
        String referenceId
) {
}
