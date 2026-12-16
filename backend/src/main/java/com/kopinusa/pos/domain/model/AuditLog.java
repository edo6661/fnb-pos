package com.kopinusa.pos.domain.model;

import com.kopinusa.pos.domain.enums.AuditEventType;

import java.time.Instant;
import java.util.UUID;

public record AuditLog(
        UUID id,
        UUID branchId,
        AuditEventType eventType,
        UUID actorUserId,
        UUID approverUserId,
        String referenceId,
        String reason,
        String beforeState,
        String afterState,
        Instant createdAt
) {
}
