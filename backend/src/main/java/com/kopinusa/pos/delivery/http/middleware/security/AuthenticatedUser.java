package com.kopinusa.pos.delivery.http.middleware.security;

import com.kopinusa.pos.domain.enums.UserRole;

import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        String username,
        String fullName,
        UserRole role,
        UUID assignedBranchId
) {
}
