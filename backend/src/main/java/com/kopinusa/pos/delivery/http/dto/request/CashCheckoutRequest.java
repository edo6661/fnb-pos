package com.kopinusa.pos.delivery.http.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CashCheckoutRequest(
        @NotNull @Min(0) Long amountTendered
) {
}
