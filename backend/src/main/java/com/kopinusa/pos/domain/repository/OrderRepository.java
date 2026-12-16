package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.model.CrossSellSuggestion;
import com.kopinusa.pos.domain.model.Order;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository {
    Order save(Order order);
    Optional<Order> findByIdWithItems(UUID id);
    Optional<Order> findByIdAndBranchIdWithItems(UUID id, UUID branchId);
    List<Order> findByBranchIdAndStatusOrdered(UUID branchId, OrderStatus status);
    long countByOrderNumberPrefix(String prefix);
    List<CrossSellSuggestion> findCrossSellSuggestions(UUID branchId, List<UUID> productIds, int limit);
}
