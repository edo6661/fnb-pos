package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.enums.ShiftStatus;
import com.kopinusa.pos.domain.model.Shift;
import com.kopinusa.pos.domain.repository.ShiftRepository;
import com.kopinusa.pos.repository.jpa.ShiftJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.ShiftEntity;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaShiftRepositoryAdapter implements ShiftRepository {

    private final ShiftJpaRepository jpaRepository;

    public JpaShiftRepositoryAdapter(ShiftJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<Shift> findOpenByBranchId(UUID branchId) {
        return jpaRepository.findFirstByBranchIdAndStatus(branchId, ShiftStatus.OPEN).map(this::toDomain);
    }

    @Override
    public Optional<Shift> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<Shift> findAllOrdered(UUID branchId) {
        List<ShiftEntity> entities = branchId == null
                ? jpaRepository.findAllByOrderByOpenedAtDesc()
                : jpaRepository.findAllByBranchIdOrderByOpenedAtDesc(branchId);
        return entities.stream().map(this::toDomain).toList();
    }

    @Override
    public Shift save(Shift shift) {
        ShiftEntity entity = shift.id() != null
                ? jpaRepository.findById(shift.id()).orElseGet(ShiftEntity::new)
                : new ShiftEntity();
        entity.setBranchId(shift.branchId());
        entity.setCashierId(shift.cashierId());
        entity.setStatus(shift.status());
        entity.setOpeningCash(shift.openingCash());
        entity.setExpectedCash(shift.expectedCash());
        entity.setActualCash(shift.actualCash());
        entity.setVariance(shift.variance());
        entity.setNotes(shift.notes());
        if (shift.openedAt() != null) {
            entity.setOpenedAt(shift.openedAt());
        }
        entity.setClosedAt(shift.closedAt());
        return toDomain(jpaRepository.save(entity));
    }

    @Override
    public long count() {
        return jpaRepository.count();
    }

    private Shift toDomain(ShiftEntity e) {
        return new Shift(
                e.getId(),
                e.getBranchId(),
                e.getCashierId(),
                e.getStatus(),
                e.getOpeningCash(),
                e.getExpectedCash(),
                e.getActualCash(),
                e.getVariance(),
                e.getNotes(),
                e.getOpenedAt(),
                e.getClosedAt()
        );
    }
}
