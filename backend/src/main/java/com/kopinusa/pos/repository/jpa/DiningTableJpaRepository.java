package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.repository.jpa.entity.DiningTableEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DiningTableJpaRepository extends JpaRepository<DiningTableEntity, UUID> {
    List<DiningTableEntity> findAllByBranchIdOrderByCodeAsc(UUID branchId);
    List<DiningTableEntity> findAllByBranchIdAndActiveTrueOrderByCodeAsc(UUID branchId);
    Optional<DiningTableEntity> findByIdAndBranchId(UUID id, UUID branchId);
    boolean existsByBranchIdAndCode(UUID branchId, String code);
    boolean existsByBranchIdAndCodeAndIdNot(UUID branchId, String code, UUID id);
}
