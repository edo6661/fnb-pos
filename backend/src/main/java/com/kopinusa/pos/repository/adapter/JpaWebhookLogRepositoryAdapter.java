package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.enums.WebhookSignatureStatus;
import com.kopinusa.pos.domain.model.PagedData;
import com.kopinusa.pos.domain.model.WebhookLog;
import com.kopinusa.pos.domain.repository.WebhookLogRepository;
import com.kopinusa.pos.repository.jpa.WebhookLogJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.WebhookLogEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaWebhookLogRepositoryAdapter implements WebhookLogRepository {

    private final WebhookLogJpaRepository jpaRepository;
    private final EntityManager entityManager;

    public JpaWebhookLogRepositoryAdapter(WebhookLogJpaRepository jpaRepository, EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<WebhookLog> findByIdempotencyKey(UUID idempotencyKey) {
        return jpaRepository.findByIdempotencyKey(idempotencyKey).map(this::toDomain);
    }

    @Override
    public WebhookLog save(WebhookLog log) {
        WebhookLogEntity e = log.id() != null
                ? jpaRepository.findById(log.id()).orElseGet(WebhookLogEntity::new)
                : new WebhookLogEntity();
        e.setOrderId(log.orderId());
        e.setBranchId(log.branchId());
        e.setIdempotencyKey(log.idempotencyKey());
        e.setEventType(log.eventType());
        e.setSignatureStatus(log.signatureStatus());
        e.setHttpStatus(log.httpStatus());
        e.setDuplicate(log.duplicate());
        e.setRequestPayload(log.requestPayload());
        e.setResponsePayload(log.responsePayload());
        if (log.createdAt() != null) {
            e.setCreatedAt(log.createdAt());
        }
        return toDomain(jpaRepository.save(e));
    }

    @Override
    public PagedData<WebhookLog> findFiltered(
            UUID branchId,
            WebhookSignatureStatus signatureStatus,
            Boolean duplicate,
            Instant from,
            Instant to,
            int page,
            int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);

        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        CriteriaQuery<WebhookLogEntity> cq = cb.createQuery(WebhookLogEntity.class);
        Root<WebhookLogEntity> root = cq.from(WebhookLogEntity.class);
        List<Predicate> predicates = buildPredicates(cb, root, branchId, signatureStatus, duplicate, from, to);
        cq.where(predicates.toArray(new Predicate[0]));
        cq.orderBy(cb.desc(root.get("createdAt")));

        List<WebhookLog> content = entityManager.createQuery(cq)
                .setFirstResult(safePage * safeSize)
                .setMaxResults(safeSize)
                .getResultList()
                .stream()
                .map(this::toDomain)
                .toList();

        CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
        Root<WebhookLogEntity> countRoot = countQuery.from(WebhookLogEntity.class);
        List<Predicate> countPredicates = buildPredicates(cb, countRoot, branchId, signatureStatus, duplicate, from, to);
        countQuery.select(cb.count(countRoot));
        countQuery.where(countPredicates.toArray(new Predicate[0]));
        long totalElements = entityManager.createQuery(countQuery).getSingleResult();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);

        return new PagedData<>(content, safePage, safeSize, totalElements, totalPages);
    }

    private List<Predicate> buildPredicates(
            CriteriaBuilder cb,
            Root<WebhookLogEntity> root,
            UUID branchId,
            WebhookSignatureStatus signatureStatus,
            Boolean duplicate,
            Instant from,
            Instant to
    ) {
        List<Predicate> predicates = new ArrayList<>();
        if (branchId != null) {
            predicates.add(cb.equal(root.get("branchId"), branchId));
        }
        if (signatureStatus != null) {
            predicates.add(cb.equal(root.get("signatureStatus"), signatureStatus));
        }
        if (duplicate != null) {
            predicates.add(cb.equal(root.get("duplicate"), duplicate));
        }
        if (from != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
        }
        if (to != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
        }
        return predicates;
    }

    private WebhookLog toDomain(WebhookLogEntity e) {
        return new WebhookLog(
                e.getId(),
                e.getOrderId(),
                e.getBranchId(),
                e.getIdempotencyKey(),
                e.getEventType(),
                e.getSignatureStatus(),
                e.getHttpStatus(),
                e.isDuplicate(),
                e.getRequestPayload(),
                e.getResponsePayload(),
                e.getCreatedAt()
        );
    }
}
