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
    Branch save(Branch branch);
    long count();
}
