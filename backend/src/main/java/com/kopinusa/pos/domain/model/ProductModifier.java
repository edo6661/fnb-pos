package com.kopinusa.pos.domain.model;

import java.util.UUID;

public record ProductModifier(
        UUID id,
        UUID modifierGroupId,
        String name,
        long priceDelta,
        boolean isDefault,
        boolean active,
        int sortOrder
) {
}
