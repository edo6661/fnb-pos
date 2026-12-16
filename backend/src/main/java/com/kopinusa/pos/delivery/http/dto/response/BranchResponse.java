package com.kopinusa.pos.delivery.http.dto.response;

import java.util.UUID;

import com.kopinusa.pos.domain.model.Branch;

public record BranchResponse(
        UUID id,
        String code,
        String name,
        String address,
        String phone,
        String timezone,
        boolean active
) {
    public static BranchResponse from(Branch branch) {
        return new BranchResponse(
                branch.id(),
                branch.code(),
                branch.name(),
                branch.address(),
                branch.phone(),
                branch.timezone(),
                branch.active()
        );
    }
}
