package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.model.CrossSellSuggestion;

import java.util.UUID;

public record CrossSellResponse(
        UUID productId,
        String sku,
        String name,
        long sellingPrice,
        String imagePath,
        int stockQty,
        long coOccurrenceCount
) {
    public static CrossSellResponse from(CrossSellSuggestion s) {
        return new CrossSellResponse(
                s.productId(),
                s.sku(),
                s.name(),
                s.sellingPrice(),
                s.imagePath(),
                s.stockQty(),
                s.coOccurrenceCount()
        );
    }
}
