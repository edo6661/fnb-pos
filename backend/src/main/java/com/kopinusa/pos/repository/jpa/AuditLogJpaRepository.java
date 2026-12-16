package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.repository.jpa.entity.AuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AuditLogJpaRepository extends JpaRepository<AuditLogEntity, UUID> {

    @Query("""
            SELECT a FROM AuditLogEntity a
            WHERE (:branchId IS NULL OR a.branchId = :branchId)
              AND (:eventType IS NULL OR a.eventType = :eventType)
              AND a.createdAt >= :fromInstant
              AND a.createdAt <= :toInstant
            ORDER BY a.createdAt DESC
            """)
    List<AuditLogEntity> findFiltered(
            @Param("branchId") UUID branchId,
            @Param("eventType") AuditEventType eventType,
            @Param("fromInstant") Instant fromInstant,
            @Param("toInstant") Instant toInstant
    );
}
