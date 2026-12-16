package com.kopinusa.pos.delivery.http.dto.request;

import com.kopinusa.pos.domain.enums.UserRole;
import jakarta.validation.constraints.NotNull;

public record DemoLoginRequest(
        @NotNull(message = "Role is required")
        UserRole role,
        String username
) {
}
