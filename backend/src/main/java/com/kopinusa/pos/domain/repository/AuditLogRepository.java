package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.domain.model.AuditLog;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AuditLogRepository {
    AuditLog save(AuditLog auditLog);
    List<AuditLog> findFiltered(UUID branchId, AuditEventType eventType, Instant from, Instant to);
}
