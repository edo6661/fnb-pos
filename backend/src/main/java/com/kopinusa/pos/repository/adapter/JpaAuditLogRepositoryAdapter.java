package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.model.AuditLog;
import com.kopinusa.pos.domain.repository.AuditLogRepository;
import com.kopinusa.pos.repository.jpa.AuditLogJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.AuditLogEntity;
import org.springframework.stereotype.Repository;

@Repository
public class JpaAuditLogRepositoryAdapter implements AuditLogRepository {

    private final AuditLogJpaRepository jpaRepository;

    public JpaAuditLogRepositoryAdapter(AuditLogJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public AuditLog save(AuditLog auditLog) {
        AuditLogEntity e = new AuditLogEntity();
        e.setBranchId(auditLog.branchId());
        e.setEventType(auditLog.eventType());
        e.setActorUserId(auditLog.actorUserId());
        e.setApproverUserId(auditLog.approverUserId());
        e.setReferenceId(auditLog.referenceId());
        e.setReason(auditLog.reason());
        e.setBeforeState(auditLog.beforeState());
        e.setAfterState(auditLog.afterState());
        return toDomain(jpaRepository.save(e));
    }

    private AuditLog toDomain(AuditLogEntity e) {
        return new AuditLog(
                e.getId(),
                e.getBranchId(),
                e.getEventType(),
                e.getActorUserId(),
                e.getApproverUserId(),
                e.getReferenceId(),
                e.getReason(),
                e.getBeforeState(),
                e.getAfterState(),
                e.getCreatedAt()
        );
    }
}
