package com.kopinusa.pos.domain.repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface BranchStockRepository {
    Map<UUID, Integer> findStockQtyByBranchIdAndProductIds(UUID branchId, List<UUID> productIds);
    Map<UUID, Integer> findTotalStockQtyByProductIds(List<UUID> productIds);
    void ensureStockRow(UUID branchId, UUID productId, int initialQty);
}
