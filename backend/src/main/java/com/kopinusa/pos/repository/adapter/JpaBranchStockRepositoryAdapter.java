package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.model.BranchStock;
import com.kopinusa.pos.domain.repository.BranchStockRepository;
import com.kopinusa.pos.repository.jpa.BranchStockJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.BranchStockEntity;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaBranchStockRepositoryAdapter implements BranchStockRepository {

    private final BranchStockJpaRepository jpaRepository;

    public JpaBranchStockRepositoryAdapter(BranchStockJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Map<UUID, Integer> findStockQtyByBranchIdAndProductIds(UUID branchId, List<UUID> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Integer> result = new HashMap<>();
        for (BranchStockEntity entity : jpaRepository.findAllByBranchIdAndProductIdIn(branchId, productIds)) {
            result.put(entity.getProductId(), entity.getStockQty());
        }
        return result;
    }

    @Override
    public Map<UUID, Integer> findTotalStockQtyByProductIds(List<UUID> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Integer> result = new HashMap<>();
        for (BranchStockEntity entity : jpaRepository.findAllByProductIdIn(productIds)) {
            result.merge(entity.getProductId(), entity.getStockQty(), Integer::sum);
        }
        return result;
    }

    @Override
    public List<BranchStock> findAllByBranchId(UUID branchId) {
        return jpaRepository.findAllByBranchId(branchId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<BranchStock> findAll() {
        return jpaRepository.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<Integer> findStockQty(UUID branchId, UUID productId) {
        return jpaRepository.findByBranchIdAndProductId(branchId, productId)
                .map(BranchStockEntity::getStockQty);
    }

    @Override
    @Transactional
    public int deductStockIfSufficient(UUID branchId, UUID productId, int qty) {
        return jpaRepository.deductStockIfSufficient(branchId, productId, qty, java.time.Instant.now());
    }

    @Override
    @Transactional
    public int addStock(UUID branchId, UUID productId, int qty) {
        return jpaRepository.addStock(branchId, productId, qty, java.time.Instant.now());
    }

    @Override
    @Transactional
    public int setStockQty(UUID branchId, UUID productId, int qty) {
        return jpaRepository.setStockQty(branchId, productId, qty, java.time.Instant.now());
    }

    @Override
    @Transactional
    public void ensureStockRow(UUID branchId, UUID productId, int initialQty) {
        if (jpaRepository.findByBranchIdAndProductId(branchId, productId).isEmpty()) {
            BranchStockEntity entity = new BranchStockEntity();
            entity.setBranchId(branchId);
            entity.setProductId(productId);
            entity.setStockQty(Math.max(0, initialQty));
            jpaRepository.save(entity);
        }
    }

    private BranchStock toDomain(BranchStockEntity e) {
        return new BranchStock(e.getId(), e.getBranchId(), e.getProductId(), e.getStockQty(), e.getUpdatedAt());
    }
}
