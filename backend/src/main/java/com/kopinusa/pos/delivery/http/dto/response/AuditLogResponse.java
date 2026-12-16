package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.domain.model.AuditLog;
import com.kopinusa.pos.usecase.audit.AuditLogUseCase.EnrichedAuditLog;

import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        UUID branchId,
        String branchName,
        AuditEventType eventType,
        UUID actorUserId,
        String actorName,
        UUID approverUserId,
        String approverName,
        String referenceId,
        String reason,
        String beforeState,
        String afterState,
        Instant createdAt
) {
    public static AuditLogResponse from(EnrichedAuditLog item) {
        AuditLog l = item.log();
        return new AuditLogResponse(
                l.id(),
                l.branchId(),
                item.branchName(),
                l.eventType(),
                l.actorUserId(),
                item.actorName(),
                l.approverUserId(),
                item.approverName(),
                l.referenceId(),
                l.reason(),
                l.beforeState(),
                l.afterState(),
                l.createdAt()
        );
    }
}
