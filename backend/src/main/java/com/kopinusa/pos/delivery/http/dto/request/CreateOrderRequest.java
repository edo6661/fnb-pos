package com.kopinusa.pos.delivery.http.dto.request;

import com.kopinusa.pos.domain.enums.OrderType;
import com.kopinusa.pos.domain.enums.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CreateOrderRequest(
        @NotNull OrderType orderType,
        UUID tableId,
        @Min(0) @Max(100) Integer discountPercent,
        String supervisorPin,
        PaymentMethod paymentMethod,
        @Min(0) Long amountTendered,
        @NotEmpty @Valid List<OrderItemRequest> items
) {
    public record OrderItemRequest(
            @NotNull UUID productId,
            @Min(1) int qty,
            List<UUID> modifierIds,
            @Size(max = 255) String notes
    ) {
    }
}
