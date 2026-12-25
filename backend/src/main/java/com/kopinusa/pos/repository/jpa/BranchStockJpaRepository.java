package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.repository.jpa.entity.BranchStockEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BranchStockJpaRepository extends JpaRepository<BranchStockEntity, UUID> {
    List<BranchStockEntity> findAllByBranchId(UUID branchId);
    List<BranchStockEntity> findAllByBranchIdAndProductIdIn(UUID branchId, Collection<UUID> productIds);
    List<BranchStockEntity> findAllByProductIdIn(Collection<UUID> productIds);
    Optional<BranchStockEntity> findByBranchIdAndProductId(UUID branchId, UUID productId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE BranchStockEntity b
            SET b.stockQty = b.stockQty - :qty,
                b.updatedAt = :now
            WHERE b.branchId = :branchId
              AND b.productId = :productId
              AND b.stockQty >= :qty
            """)
    int deductStockIfSufficient(
            @Param("branchId") UUID branchId,
            @Param("productId") UUID productId,
            @Param("qty") int qty,
            @Param("now") java.time.Instant now
    );

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE BranchStockEntity b
            SET b.stockQty = b.stockQty + :qty,
                b.updatedAt = :now
            WHERE b.branchId = :branchId
              AND b.productId = :productId
            """)
    int addStock(
            @Param("branchId") UUID branchId,
            @Param("productId") UUID productId,
            @Param("qty") int qty,
            @Param("now") java.time.Instant now
    );

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE BranchStockEntity b
            SET b.stockQty = :qty,
                b.updatedAt = :now
            WHERE b.branchId = :branchId
              AND b.productId = :productId
            """)
    int setStockQty(
            @Param("branchId") UUID branchId,
            @Param("productId") UUID productId,
            @Param("qty") int qty,
            @Param("now") java.time.Instant now
    );
}
