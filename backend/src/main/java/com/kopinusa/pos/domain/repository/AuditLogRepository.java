package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.model.AuditLog;

public interface AuditLogRepository {
    AuditLog save(AuditLog auditLog);
}
