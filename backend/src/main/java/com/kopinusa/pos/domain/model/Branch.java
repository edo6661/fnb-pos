package com.kopinusa.pos.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Branch(
        UUID id,
        String code,
        String name,
        String address,
        String phone,
        String timezone,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
