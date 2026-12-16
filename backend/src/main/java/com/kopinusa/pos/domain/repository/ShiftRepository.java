package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.model.Shift;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShiftRepository {
    Optional<Shift> findOpenByBranchId(UUID branchId);
    Optional<Shift> findById(UUID id);
    List<Shift> findAllOrdered(UUID branchId);
    Shift save(Shift shift);
    long count();
}
