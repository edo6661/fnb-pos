package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.repository.jpa.entity.WebhookLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface WebhookLogJpaRepository extends JpaRepository<WebhookLogEntity, UUID> {
    Optional<WebhookLogEntity> findByIdempotencyKey(UUID idempotencyKey);
}
