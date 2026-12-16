package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.User;

import java.util.UUID;

public record UserResponse(
        UUID id,
        String username,
        String email,
        String fullName,
        UserRole role,
        UUID assignedBranchId,
        BranchResponse assignedBranch
) {
    public static UserResponse from(User user, Branch branch) {
        return new UserResponse(
                user.id(),
                user.username(),
                user.email(),
                user.fullName(),
                user.role(),
                user.branchId(),
                branch != null ? BranchResponse.from(branch) : null
        );
    }
}
