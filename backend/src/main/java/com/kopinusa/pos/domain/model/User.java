package com.kopinusa.pos.domain.model;

import com.kopinusa.pos.domain.enums.UserRole;

import java.time.Instant;
import java.util.UUID;

public record User(
        UUID id,
        UUID branchId,
        String username,
        String email,
        String fullName,
        String passwordHash,
        UserRole role,
        String supervisorPinHash,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
