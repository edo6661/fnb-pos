package com.kopinusa.pos.domain.model;

import com.kopinusa.pos.domain.enums.TableStatus;

import java.time.Instant;
import java.util.UUID;

public record DiningTable(
        UUID id,
        UUID branchId,
        String code,
        String name,
        int capacity,
        TableStatus status,
        UUID activeOrderId,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
