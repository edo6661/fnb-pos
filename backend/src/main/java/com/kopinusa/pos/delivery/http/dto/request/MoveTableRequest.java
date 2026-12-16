package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record MoveTableRequest(
        @NotNull UUID targetTableId
) {
}
