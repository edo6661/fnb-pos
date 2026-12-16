package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.enums.WebhookSignatureStatus;
import com.kopinusa.pos.usecase.pos.QrisWebhookUseCase.QrisWebhookResult;

import java.util.UUID;

public record QrisWebhookResponse(
        UUID orderId,
        UUID idempotencyKey,
        OrderStatus orderStatus,
        boolean duplicate,
        WebhookSignatureStatus signatureStatus,
        String message
) {
    public static QrisWebhookResponse from(QrisWebhookResult r) {
        return new QrisWebhookResponse(
                r.orderId(),
                r.idempotencyKey(),
                r.orderStatus(),
                r.duplicate(),
                r.signatureStatus(),
                r.message()
        );
    }
}
