package com.kopinusa.pos.domain.model;

import com.kopinusa.pos.domain.enums.ModifierSelectionType;

import java.util.List;
import java.util.UUID;

public record ModifierGroup(
        UUID id,
        UUID productId,
        String name,
        ModifierSelectionType selectionType,
        boolean required,
        int sortOrder,
        List<ProductModifier> modifiers
) {
}
