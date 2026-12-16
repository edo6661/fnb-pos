package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.usecase.inventory.InventoryUseCase.OpnameItemResult;
import com.kopinusa.pos.usecase.inventory.InventoryUseCase.StockOpnameResult;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record StockOpnameResponse(
        String referenceId,
        UUID branchId,
        String branchName,
        long totalFinancialVariance,
        int adjustedItemCount,
        List<OpnameItemResponse> items,
        Instant createdAt
) {
    public record OpnameItemResponse(
            UUID productId,
            String sku,
            String productName,
            int systemStock,
            int physicalStock,
            int variance,
            long unitCostPrice,
            long financialVariance
    ) {
        public static OpnameItemResponse from(OpnameItemResult r) {
            return new OpnameItemResponse(
                    r.productId(),
                    r.sku(),
                    r.productName(),
                    r.systemStock(),
                    r.physicalStock(),
                    r.variance(),
                    r.unitCostPrice(),
                    r.financialVariance()
            );
        }
    }

    public static StockOpnameResponse from(StockOpnameResult result) {
        return new StockOpnameResponse(
                result.referenceId(),
                result.branchId(),
                result.branchName(),
                result.totalFinancialVariance(),
                result.adjustedItemCount(),
                result.items().stream().map(OpnameItemResponse::from).toList(),
                result.createdAt()
        );
    }
}
