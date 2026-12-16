package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record QrisWebhookRequest(
        @NotNull UUID orderId,
        @NotNull UUID idempotencyKey,
        @NotBlank String eventType,
        Long amount
) {
}
