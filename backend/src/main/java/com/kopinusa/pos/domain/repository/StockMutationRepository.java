package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.enums.StockMutationType;
import com.kopinusa.pos.domain.model.StockMutation;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface StockMutationRepository {
    StockMutation save(StockMutation mutation);
    List<StockMutation> saveAll(List<StockMutation> mutations);
    List<StockMutation> findFiltered(UUID branchId, UUID productId, StockMutationType type, Instant from, Instant to);
}
