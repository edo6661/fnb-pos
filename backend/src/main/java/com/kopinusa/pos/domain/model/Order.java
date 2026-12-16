package com.kopinusa.pos.domain.model;

import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.enums.OrderType;
import com.kopinusa.pos.domain.enums.PaymentMethod;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Order(
        UUID id,
        UUID branchId,
        UUID shiftId,
        UUID cashierId,
        UUID tableId,
        String orderNumber,
        OrderType orderType,
        OrderStatus status,
        PaymentMethod paymentMethod,
        long subtotal,
        int discountPercent,
        long discountAmount,
        long netSubtotal,
        long serviceCharge,
        long taxAmount,
        long grandTotal,
        Long amountTendered,
        Long changeAmount,
        UUID discountApprovedBy,
        String voidReason,
        UUID voidedBy,
        UUID voidApprovedBy,
        boolean approvedByPin,
        Instant createdAt,
        Instant updatedAt,
        Instant paidAt,
        Instant voidedAt,
        Instant cancelledAt,
        List<OrderItem> items
) {
}
