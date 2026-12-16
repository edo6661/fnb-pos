package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.enums.WebhookSignatureStatus;
import com.kopinusa.pos.domain.model.WebhookLog;
import com.kopinusa.pos.usecase.webhook.WebhookLogUseCase.EnrichedWebhookLog;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public record WebhookLogResponse(
        UUID id,
        UUID orderId,
        UUID branchId,
        String branchName,
        UUID idempotencyKey,
        String eventType,
        WebhookSignatureStatus signatureStatus,
        int httpStatus,
        boolean duplicate,
        String requestPayload,
        String responsePayload,
        Instant createdAt,
        String createdAtWib
) {
    private static final ZoneId WIB_ZONE = ZoneId.of("Asia/Jakarta");
    private static final DateTimeFormatter WIB_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'WIB'");

    public static WebhookLogResponse from(EnrichedWebhookLog item) {
        WebhookLog w = item.log();
        String wib = w.createdAt() != null
                ? ZonedDateTime.ofInstant(w.createdAt(), WIB_ZONE).format(WIB_FORMATTER)
                : "";
        return new WebhookLogResponse(
                w.id(),
                w.orderId(),
                w.branchId(),
                item.branchName(),
                w.idempotencyKey(),
                w.eventType(),
                w.signatureStatus(),
                w.httpStatus(),
                w.duplicate(),
                w.requestPayload(),
                w.responsePayload(),
                w.createdAt(),
                wib
        );
    }
}
