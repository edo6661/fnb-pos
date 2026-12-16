package com.kopinusa.pos.domain.model;

import java.time.Instant;
import java.util.UUID;

public record BranchStock(
        UUID id,
        UUID branchId,
        UUID productId,
        int stockQty,
        Instant updatedAt
) {
}
