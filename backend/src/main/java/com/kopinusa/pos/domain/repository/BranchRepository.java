package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.model.Branch;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BranchRepository {
    List<Branch> findAllActive();
    List<Branch> findAll();
    Optional<Branch> findById(UUID id);
    Optional<Branch> findByCode(String code);
    /**
     * holds the branch row until the transaction ends, so orders, stock, tables and shifts
     * of one branch change one at a time. call it before reading any row that will be changed.
     */
    void lockForUpdate(UUID id);
    Branch save(Branch branch);
    long count();
}
