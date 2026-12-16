package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.usecase.pos.PosOrderUseCase.QrisInitiationResult;

import java.util.UUID;

public record QrisInitResponse(
        UUID orderId,
        String orderNumber,
        long grandTotal,
        OrderStatus status,
        UUID idempotencyKey,
        String qrContent
) {
    public static QrisInitResponse from(QrisInitiationResult r) {
        return new QrisInitResponse(
                r.order().id(),
                r.order().orderNumber(),
                r.order().grandTotal(),
                r.order().status(),
                r.idempotencyKey(),
                r.qrContent()
        );
    }
}
