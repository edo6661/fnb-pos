package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.model.DiningTable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DiningTableRepository {
    List<DiningTable> findByBranchIdOrdered(UUID branchId, boolean activeOnly);
    Optional<DiningTable> findById(UUID id);
    Optional<DiningTable> findByIdAndBranchId(UUID id, UUID branchId);
    boolean existsByBranchIdAndCode(UUID branchId, String code);
    boolean existsByBranchIdAndCodeAndIdNot(UUID branchId, String code, UUID id);
    DiningTable save(DiningTable table);
    void deleteById(UUID id);
    long count();
}
