package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.model.StockMutation;

import java.util.List;

public interface StockMutationRepository {
    StockMutation save(StockMutation mutation);
    List<StockMutation> saveAll(List<StockMutation> mutations);
}
