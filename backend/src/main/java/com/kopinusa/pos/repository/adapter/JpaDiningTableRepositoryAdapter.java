package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.model.DiningTable;
import com.kopinusa.pos.domain.repository.DiningTableRepository;
import com.kopinusa.pos.repository.jpa.DiningTableJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.DiningTableEntity;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaDiningTableRepositoryAdapter implements DiningTableRepository {

    private final DiningTableJpaRepository jpaRepository;

    public JpaDiningTableRepositoryAdapter(DiningTableJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public List<DiningTable> findByBranchIdOrdered(UUID branchId, boolean activeOnly) {
        List<DiningTableEntity> entities = activeOnly
                ? jpaRepository.findAllByBranchIdAndActiveTrueOrderByCodeAsc(branchId)
                : jpaRepository.findAllByBranchIdOrderByCodeAsc(branchId);
        return entities.stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<DiningTable> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<DiningTable> findByIdAndBranchId(UUID id, UUID branchId) {
        return jpaRepository.findByIdAndBranchId(id, branchId).map(this::toDomain);
    }

    @Override
    public boolean existsByBranchIdAndCode(UUID branchId, String code) {
        return jpaRepository.existsByBranchIdAndCode(branchId, code);
    }

    @Override
    public boolean existsByBranchIdAndCodeAndIdNot(UUID branchId, String code, UUID id) {
        return jpaRepository.existsByBranchIdAndCodeAndIdNot(branchId, code, id);
    }

    @Override
    public DiningTable save(DiningTable table) {
        DiningTableEntity entity = table.id() != null
                ? jpaRepository.findById(table.id()).orElseGet(DiningTableEntity::new)
                : new DiningTableEntity();
        entity.setBranchId(table.branchId());
        entity.setCode(table.code());
        entity.setName(table.name());
        entity.setCapacity(table.capacity());
        entity.setStatus(table.status());
        entity.setActiveOrderId(table.activeOrderId());
        entity.setActive(table.active());
        return toDomain(jpaRepository.save(entity));
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }

    @Override
    public long count() {
        return jpaRepository.count();
    }

    private DiningTable toDomain(DiningTableEntity e) {
        return new DiningTable(
                e.getId(), e.getBranchId(), e.getCode(), e.getName(), e.getCapacity(),
                e.getStatus(), e.getActiveOrderId(), e.isActive(), e.getCreatedAt(), e.getUpdatedAt()
        );
    }
}
