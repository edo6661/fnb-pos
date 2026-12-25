package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.enums.PaymentMethod;
import com.kopinusa.pos.repository.jpa.entity.OrderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderJpaRepository extends JpaRepository<OrderEntity, UUID> {

    @Query("""
            SELECT DISTINCT o FROM OrderEntity o
            LEFT JOIN FETCH o.items i
            WHERE o.id = :id
            """)
    Optional<OrderEntity> findByIdWithItems(@Param("id") UUID id);

    @Query("SELECT o.branchId FROM OrderEntity o WHERE o.id = :id")
    Optional<UUID> findBranchIdById(@Param("id") UUID id);

    @Query("""
            SELECT DISTINCT o FROM OrderEntity o
            LEFT JOIN FETCH o.items i
            WHERE o.id = :id AND o.branchId = :branchId
            """)
    Optional<OrderEntity> findByIdAndBranchIdWithItems(@Param("id") UUID id, @Param("branchId") UUID branchId);

    @Query("""
            SELECT DISTINCT o FROM OrderEntity o
            LEFT JOIN FETCH o.items i
            WHERE o.branchId = :branchId AND (:status IS NULL OR o.status = :status)
            ORDER BY o.createdAt DESC
            """)
    List<OrderEntity> findByBranchIdAndStatusOrdered(@Param("branchId") UUID branchId, @Param("status") OrderStatus status);

    @Query("""
            SELECT DISTINCT o FROM OrderEntity o
            LEFT JOIN FETCH o.items i
            WHERE o.shiftId = :shiftId
            ORDER BY o.createdAt DESC
            """)
    List<OrderEntity> findByShiftId(@Param("shiftId") UUID shiftId);

    @Query("""
            SELECT DISTINCT o FROM OrderEntity o
            LEFT JOIN FETCH o.items i
            WHERE (:branchId IS NULL OR o.branchId = :branchId)
              AND (:status IS NULL OR o.status = :status)
              AND (:paymentMethod IS NULL OR o.paymentMethod = :paymentMethod)
              AND o.createdAt >= :fromInstant
              AND o.createdAt <= :toInstant
              AND LOWER(o.orderNumber) LIKE :searchPattern
            ORDER BY o.createdAt DESC
            """)
    List<OrderEntity> findOrdersFiltered(
            @Param("branchId") UUID branchId,
            @Param("status") OrderStatus status,
            @Param("paymentMethod") PaymentMethod paymentMethod,
            @Param("fromInstant") Instant fromInstant,
            @Param("toInstant") Instant toInstant,
            @Param("searchPattern") String searchPattern
    );

    long countByOrderNumberStartingWith(String prefix);

    interface CrossSellProjection {
        Object getProductId();
        String getSku();
        String getName();
        long getSellingPrice();
        String getImagePath();
        int getStockQty();
        long getCoOccurrenceCount();
    }

    @Query(value = """
            SELECT
                p.id AS productId,
                p.sku AS sku,
                p.name AS name,
                p.selling_price AS sellingPrice,
                p.image_path AS imagePath,
                bs.stock_qty AS stockQty,
                COUNT(DISTINCT oi2.order_id) AS coOccurrenceCount
            FROM order_items oi1
            JOIN order_items oi2
                ON oi1.order_id = oi2.order_id
                AND oi2.product_id NOT IN (:productIds)
            JOIN orders o
                ON o.id = oi1.order_id
                AND o.status = 'PAID'
            JOIN products p
                ON p.id = oi2.product_id
                AND p.is_active = TRUE
            JOIN branch_stocks bs
                ON bs.product_id = p.id
                AND bs.branch_id = :branchId
                AND bs.stock_qty > 0
            WHERE oi1.product_id IN (:productIds)
            GROUP BY p.id, p.sku, p.name, p.selling_price, p.image_path, bs.stock_qty
            ORDER BY coOccurrenceCount DESC, p.name ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<CrossSellProjection> findCrossSellSuggestions(
            @Param("branchId") UUID branchId,
            @Param("productIds") Collection<UUID> productIds,
            @Param("limit") int limit
    );
}
