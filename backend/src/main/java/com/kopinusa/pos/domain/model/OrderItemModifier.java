package com.kopinusa.pos.domain.model;

import java.util.UUID;

public record OrderItemModifier(
        UUID id,
        UUID orderItemId,
        UUID modifierId,
        String groupNameSnapshot,
        String modifierNameSnapshot,
        long priceDeltaSnapshot
) {
}
