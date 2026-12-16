package com.kopinusa.pos.domain.model;

import com.kopinusa.pos.domain.enums.WebhookSignatureStatus;

import java.time.Instant;
import java.util.UUID;

public record WebhookLog(
        UUID id,
        UUID orderId,
        UUID branchId,
        UUID idempotencyKey,
        String eventType,
        WebhookSignatureStatus signatureStatus,
        int httpStatus,
        boolean duplicate,
        String requestPayload,
        String responsePayload,
        Instant createdAt
) {
}
