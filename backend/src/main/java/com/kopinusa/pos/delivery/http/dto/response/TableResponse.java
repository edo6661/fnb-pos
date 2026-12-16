package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.enums.TableStatus;
import com.kopinusa.pos.domain.model.DiningTable;

import java.util.UUID;

public record TableResponse(
        UUID id,
        UUID branchId,
        String code,
        String name,
        int capacity,
        TableStatus status,
        UUID activeOrderId,
        boolean active
) {
    public static TableResponse from(DiningTable table) {
        return new TableResponse(
                table.id(),
                table.branchId(),
                table.code(),
                table.name(),
                table.capacity(),
                table.status(),
                table.activeOrderId(),
                table.active()
        );
    }
}
