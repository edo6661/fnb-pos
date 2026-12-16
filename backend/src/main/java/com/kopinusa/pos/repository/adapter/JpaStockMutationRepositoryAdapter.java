package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.enums.StockMutationType;
import com.kopinusa.pos.domain.model.StockMutation;
import com.kopinusa.pos.domain.repository.StockMutationRepository;
import com.kopinusa.pos.repository.jpa.StockMutationJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.StockMutationEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Repository
public class JpaStockMutationRepositoryAdapter implements StockMutationRepository {

    private final StockMutationJpaRepository jpaRepository;
    private final EntityManager entityManager;

    public JpaStockMutationRepositoryAdapter(StockMutationJpaRepository jpaRepository, EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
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

    @Override
    public List<StockMutation> findFiltered(
            UUID branchId,
            UUID productId,
            StockMutationType type,
            Instant from,
            Instant to
    ) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<StockMutationEntity> cq = cb.createQuery(StockMutationEntity.class);
        Root<StockMutationEntity> root = cq.from(StockMutationEntity.class);

        List<Predicate> predicates = new ArrayList<>();
        if (branchId != null) {
            predicates.add(cb.equal(root.get("branchId"), branchId));
        }
        if (productId != null) {
            predicates.add(cb.equal(root.get("productId"), productId));
        }
        if (type != null) {
            predicates.add(cb.equal(root.get("type"), type));
        }
        if (from != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
        }
        if (to != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
        }

        cq.where(predicates.toArray(new Predicate[0]));
        cq.orderBy(cb.desc(root.get("createdAt")));

        return entityManager.createQuery(cq).getResultList().stream()
                .map(this::toDomain)
                .toList();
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
