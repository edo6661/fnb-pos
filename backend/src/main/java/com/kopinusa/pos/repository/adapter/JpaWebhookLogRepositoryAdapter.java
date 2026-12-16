package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.model.WebhookLog;
import com.kopinusa.pos.domain.repository.WebhookLogRepository;
import com.kopinusa.pos.repository.jpa.WebhookLogJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.WebhookLogEntity;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaWebhookLogRepositoryAdapter implements WebhookLogRepository {

    private final WebhookLogJpaRepository jpaRepository;

    public JpaWebhookLogRepositoryAdapter(WebhookLogJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<WebhookLog> findByIdempotencyKey(UUID idempotencyKey) {
        return jpaRepository.findByIdempotencyKey(idempotencyKey).map(this::toDomain);
    }

    @Override
    public WebhookLog save(WebhookLog log) {
        WebhookLogEntity e = new WebhookLogEntity();
        e.setOrderId(log.orderId());
        e.setBranchId(log.branchId());
        e.setIdempotencyKey(log.idempotencyKey());
        e.setEventType(log.eventType());
        e.setSignatureStatus(log.signatureStatus());
        e.setHttpStatus(log.httpStatus());
        e.setDuplicate(log.duplicate());
        e.setRequestPayload(log.requestPayload());
        e.setResponsePayload(log.responsePayload());
        return toDomain(jpaRepository.save(e));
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
