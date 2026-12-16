package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.repository.jpa.entity.BranchEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BranchJpaRepository extends JpaRepository<BranchEntity, UUID> {
    List<BranchEntity> findAllByActiveTrueOrderByNameAsc();
    List<BranchEntity> findAllByOrderByNameAsc();
    Optional<BranchEntity> findByCode(String code);
}
