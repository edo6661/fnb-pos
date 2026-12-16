package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.model.StockMutation;
import com.kopinusa.pos.domain.repository.StockMutationRepository;
import com.kopinusa.pos.repository.jpa.StockMutationJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.StockMutationEntity;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class JpaStockMutationRepositoryAdapter implements StockMutationRepository {

    private final StockMutationJpaRepository jpaRepository;

    public JpaStockMutationRepositoryAdapter(StockMutationJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public StockMutation save(StockMutation mutation) {
        return toDomain(jpaRepository.save(toEntity(mutation)));
    }

    @Override
    public List<StockMutation> saveAll(List<StockMutation> mutations) {
        List<StockMutationEntity> entities = mutations.stream().map(this::toEntity).toList();
        return jpaRepository.saveAll(entities).stream().map(this::toDomain).toList();
    }

    private StockMutationEntity toEntity(StockMutation m) {
        StockMutationEntity e = new StockMutationEntity();
        e.setBranchId(m.branchId());
        e.setProductId(m.productId());
        e.setActorUserId(m.actorUserId());
        e.setType(m.type());
        e.setQtyChange(m.qtyChange());
        e.setStockBefore(m.stockBefore());
        e.setStockAfter(m.stockAfter());
        e.setUnitCostPrice(m.unitCostPrice());
        e.setReferenceId(m.referenceId());
        e.setNotes(m.notes());
        if (m.createdAt() != null) {
            e.setCreatedAt(m.createdAt());
        }
        return e;
    }

    private StockMutation toDomain(StockMutationEntity e) {
        return new StockMutation(
                e.getId(),
                e.getBranchId(),
                e.getProductId(),
                e.getActorUserId(),
                e.getType(),
                e.getQtyChange(),
                e.getStockBefore(),
                e.getStockAfter(),
                e.getUnitCostPrice(),
                e.getReferenceId(),
                e.getNotes(),
                e.getCreatedAt()
        );
    }
}
