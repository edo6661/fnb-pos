package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.model.BranchStock;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface BranchStockRepository {
    Map<UUID, Integer> findStockQtyByBranchIdAndProductIds(UUID branchId, List<UUID> productIds);
    Map<UUID, Integer> findTotalStockQtyByProductIds(List<UUID> productIds);
    List<BranchStock> findAllByBranchId(UUID branchId);
    List<BranchStock> findAll();
    Optional<Integer> findStockQty(UUID branchId, UUID productId);
    int deductStockIfSufficient(UUID branchId, UUID productId, int qty);
    int addStock(UUID branchId, UUID productId, int qty);
    int setStockQty(UUID branchId, UUID productId, int qty);
    void ensureStockRow(UUID branchId, UUID productId, int initialQty);
}
