package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.repository.jpa.entity.BranchStockEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BranchStockJpaRepository extends JpaRepository<BranchStockEntity, UUID> {
    List<BranchStockEntity> findAllByBranchIdAndProductIdIn(UUID branchId, Collection<UUID> productIds);
    List<BranchStockEntity> findAllByProductIdIn(Collection<UUID> productIds);
    Optional<BranchStockEntity> findByBranchIdAndProductId(UUID branchId, UUID productId);
}
