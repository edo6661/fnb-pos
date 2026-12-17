package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.domain.model.AuditLog;
import com.kopinusa.pos.domain.repository.AuditLogRepository;
import com.kopinusa.pos.repository.jpa.AuditLogJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.AuditLogEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Repository
public class JpaAuditLogRepositoryAdapter implements AuditLogRepository {

    private final AuditLogJpaRepository jpaRepository;
    private final EntityManager entityManager;

    public JpaAuditLogRepositoryAdapter(AuditLogJpaRepository jpaRepository, EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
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
        if (auditLog.createdAt() != null) {
            e.setCreatedAt(auditLog.createdAt());
        }
        return toDomain(jpaRepository.save(e));
    }

    @Override
    public List<AuditLog> findFiltered(UUID branchId, AuditEventType eventType, Instant from, Instant to) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<AuditLogEntity> cq = cb.createQuery(AuditLogEntity.class);
        Root<AuditLogEntity> root = cq.from(AuditLogEntity.class);

        List<Predicate> predicates = new ArrayList<>();
        if (branchId != null) {
            predicates.add(cb.equal(root.get("branchId"), branchId));
        }
        if (eventType != null) {
            predicates.add(cb.equal(root.get("eventType"), eventType));
        }
        if (from != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
        }
        if (to != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
        }

        cq.where(predicates.toArray(new Predicate[0]));
        cq.orderBy(cb.desc(root.get("createdAt")));

        return entityManager.createQuery(cq).getResultList().stream()
                .map(this::toDomain)
                .toList();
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
