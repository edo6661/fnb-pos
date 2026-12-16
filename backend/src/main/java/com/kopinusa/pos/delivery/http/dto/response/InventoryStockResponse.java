package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.usecase.inventory.InventoryUseCase.InventoryStockItem;

import java.time.Instant;
import java.util.UUID;

public record InventoryStockResponse(
        UUID branchId,
        String branchName,
        UUID productId,
        String sku,
        String productName,
        UUID categoryId,
        String categoryName,
        long costPrice,
        long sellingPrice,
        int stockQty,
        int lowStockThreshold,
        boolean lowStock,
        boolean active,
        Instant updatedAt
) {
    public static InventoryStockResponse from(InventoryStockItem item) {
        return new InventoryStockResponse(
                item.branchId(),
                item.branchName(),
                item.productId(),
                item.sku(),
                item.productName(),
                item.categoryId(),
                item.categoryName(),
                item.costPrice(),
                item.sellingPrice(),
                item.stockQty(),
                item.lowStockThreshold(),
                item.lowStock(),
                item.active(),
                item.updatedAt()
        );
    }
}
