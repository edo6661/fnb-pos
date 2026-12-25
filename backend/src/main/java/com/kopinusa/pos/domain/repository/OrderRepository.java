package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.enums.PaymentMethod;
import com.kopinusa.pos.domain.model.CrossSellSuggestion;
import com.kopinusa.pos.domain.model.Order;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository {
    Order save(Order order);
    Optional<Order> findByIdWithItems(UUID id);
    Optional<UUID> findBranchIdByOrderId(UUID id);
    Optional<Order> findByIdAndBranchIdWithItems(UUID id, UUID branchId);
    List<Order> findByBranchIdAndStatusOrdered(UUID branchId, OrderStatus status);
    List<Order> findByShiftId(UUID shiftId);
    List<Order> findOrdersFiltered(
            UUID branchId,
            OrderStatus status,
            PaymentMethod paymentMethod,
            Instant from,
            Instant to,
            String search
    );
    List<Order> findPaidOrdersBetween(UUID branchId, Instant from, Instant to);
    List<Order> findVoidedOrdersSince(UUID branchId, Instant since);
    long countByOrderNumberPrefix(String prefix);
    List<CrossSellSuggestion> findCrossSellSuggestions(UUID branchId, List<UUID> productIds, int limit);
}
