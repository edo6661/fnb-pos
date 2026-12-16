package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.enums.StockMutationType;
import com.kopinusa.pos.domain.model.StockMutation;
import com.kopinusa.pos.usecase.inventory.InventoryUseCase.EnrichedStockMutation;

import java.time.Instant;
import java.util.UUID;

public record StockMutationResponse(
        UUID id,
        UUID branchId,
        String branchName,
        UUID productId,
        String sku,
        String productName,
        UUID actorUserId,
        String actorName,
        StockMutationType type,
        int qtyChange,
        int stockBefore,
        int stockAfter,
        long unitCostPrice,
        String referenceId,
        String notes,
        Instant createdAt
) {
    public static StockMutationResponse from(EnrichedStockMutation item) {
        StockMutation m = item.mutation();
        return new StockMutationResponse(
                m.id(),
                m.branchId(),
                item.branchName(),
                m.productId(),
                item.sku(),
                item.productName(),
                m.actorUserId(),
                item.actorName(),
                m.type(),
                m.qtyChange(),
                m.stockBefore(),
                m.stockAfter(),
                m.unitCostPrice(),
                m.referenceId(),
                m.notes(),
                m.createdAt()
        );
    }
}
