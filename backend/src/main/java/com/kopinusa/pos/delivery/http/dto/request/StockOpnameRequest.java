package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public record StockOpnameRequest(
        String notes,
        @NotEmpty @Valid List<OpnameItemRequest> items
) {
    public record OpnameItemRequest(
            @NotNull UUID productId,
            @Min(0) int physicalStock,
            String notes
    ) {
    }
}
