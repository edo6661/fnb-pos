package com.kopinusa.pos.domain.model;

import java.util.List;
import java.util.UUID;

public record OrderItem(
        UUID id,
        UUID orderId,
        UUID productId,
        String productNameSnapshot,
        int qty,
        long unitSellingPrice,
        long unitCostPrice,
        long modifiersTotal,
        long lineTotal,
        String notes,
        List<OrderItemModifier> modifiers
) {
}
