package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.model.WebhookLog;

import java.util.Optional;
import java.util.UUID;

public interface WebhookLogRepository {
    Optional<WebhookLog> findByIdempotencyKey(UUID idempotencyKey);
    WebhookLog save(WebhookLog log);
}
