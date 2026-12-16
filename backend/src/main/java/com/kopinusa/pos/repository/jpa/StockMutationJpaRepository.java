package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.repository.jpa.entity.StockMutationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface StockMutationJpaRepository extends JpaRepository<StockMutationEntity, UUID> {
}
