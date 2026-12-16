package com.kopinusa.pos.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Product(
        UUID id,
        UUID categoryId,
        String sku,
        String slug,
        String name,
        String description,
        long sellingPrice,
        long costPrice,
        int lowStockThreshold,
        String imagePath,
        int promoDiscountPercent,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        List<ModifierGroup> modifierGroups
) {
}
