package com.kopinusa.pos.domain.model;

import com.kopinusa.pos.domain.enums.ShiftStatus;

import java.time.Instant;
import java.util.UUID;

public record Shift(
        UUID id,
        UUID branchId,
        UUID cashierId,
        ShiftStatus status,
        long openingCash,
        long expectedCash,
        Long actualCash,
        Long variance,
        String notes,
        Instant openedAt,
        Instant closedAt
) {
}
