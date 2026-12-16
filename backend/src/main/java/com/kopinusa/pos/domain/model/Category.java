package com.kopinusa.pos.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Category(
        UUID id,
        String slug,
        String name,
        int sortOrder,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
