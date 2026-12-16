package com.kopinusa.pos.domain.model;

import java.util.UUID;

public record CrossSellSuggestion(
        UUID productId,
        String sku,
        String name,
        long sellingPrice,
        String imagePath,
        int stockQty,
        long coOccurrenceCount
) {
}
