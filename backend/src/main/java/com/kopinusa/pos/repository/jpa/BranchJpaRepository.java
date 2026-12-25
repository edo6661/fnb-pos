package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.repository.jpa.entity.BranchEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BranchJpaRepository extends JpaRepository<BranchEntity, UUID> {
    List<BranchEntity> findAllByActiveTrueOrderByNameAsc();
    List<BranchEntity> findAllByOrderByNameAsc();
    Optional<BranchEntity> findByCode(String code);

    @Query(value = "SELECT id FROM branches WHERE id = :id FOR UPDATE", nativeQuery = true)
    List<Object> lockRow(@Param("id") UUID id);
}
