package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.domain.enums.ShiftStatus;
import com.kopinusa.pos.repository.jpa.entity.ShiftEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShiftJpaRepository extends JpaRepository<ShiftEntity, UUID> {
    Optional<ShiftEntity> findFirstByBranchIdAndStatus(UUID branchId, ShiftStatus status);
    List<ShiftEntity> findAllByBranchIdOrderByOpenedAtDesc(UUID branchId);
    List<ShiftEntity> findAllByOrderByOpenedAtDesc();
}
