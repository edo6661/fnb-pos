package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.repository.jpa.entity.AuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AuditLogJpaRepository extends JpaRepository<AuditLogEntity, UUID> {
}
