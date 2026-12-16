package com.kopinusa.pos.domain.model;

import com.kopinusa.pos.domain.enums.StockMutationType;

import java.time.Instant;
import java.util.UUID;

public record StockMutation(
        UUID id,
        UUID branchId,
        UUID productId,
        UUID actorUserId,
        StockMutationType type,
        int qtyChange,
        int stockBefore,
        int stockAfter,
        long unitCostPrice,
        String referenceId,
        String notes,
        Instant createdAt
) {
}
