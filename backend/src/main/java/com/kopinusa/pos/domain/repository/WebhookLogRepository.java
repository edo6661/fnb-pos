package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.enums.WebhookSignatureStatus;
import com.kopinusa.pos.domain.model.PagedData;
import com.kopinusa.pos.domain.model.WebhookLog;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface WebhookLogRepository {
    Optional<WebhookLog> findByIdempotencyKey(UUID idempotencyKey);
    WebhookLog save(WebhookLog log);
    PagedData<WebhookLog> findFiltered(
            UUID branchId,
            WebhookSignatureStatus signatureStatus,
            Boolean duplicate,
            Instant from,
            Instant to,
            int page,
            int size
    );
}
