package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.enums.OrderType;
import com.kopinusa.pos.domain.enums.PaymentMethod;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.domain.model.OrderItem;
import com.kopinusa.pos.domain.model.OrderItemModifier;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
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
        boolean approvedByPin,
        String voidReason,
        Instant createdAt,
        Instant paidAt,
        Instant voidedAt,
        Instant cancelledAt,
        List<OrderItemResponse> items
) {
    public record OrderItemModifierResponse(
            UUID id,
            UUID modifierId,
            String groupName,
            String modifierName,
            long priceDelta
    ) {
        public static OrderItemModifierResponse from(OrderItemModifier m) {
            return new OrderItemModifierResponse(
                    m.id(),
                    m.modifierId(),
                    m.groupNameSnapshot(),
                    m.modifierNameSnapshot(),
                    m.priceDeltaSnapshot()
            );
        }
    }

    public record OrderItemResponse(
            UUID id,
            UUID productId,
            String productName,
            int qty,
            long unitSellingPrice,
            long modifiersTotal,
            long lineTotal,
            String notes,
            List<OrderItemModifierResponse> modifiers
    ) {
        public static OrderItemResponse from(OrderItem i) {
            return new OrderItemResponse(
                    i.id(),
                    i.productId(),
                    i.productNameSnapshot(),
                    i.qty(),
                    i.unitSellingPrice(),
                    i.modifiersTotal(),
                    i.lineTotal(),
                    i.notes(),
                    i.modifiers() == null ? List.of() : i.modifiers().stream().map(OrderItemModifierResponse::from).toList()
            );
        }
    }

    public static OrderResponse from(Order o) {
        return new OrderResponse(
                o.id(),
                o.branchId(),
                o.shiftId(),
                o.cashierId(),
                o.tableId(),
                o.orderNumber(),
                o.orderType(),
                o.status(),
                o.paymentMethod(),
                o.subtotal(),
                o.discountPercent(),
                o.discountAmount(),
                o.netSubtotal(),
                o.serviceCharge(),
                o.taxAmount(),
                o.grandTotal(),
                o.amountTendered(),
                o.changeAmount(),
                o.approvedByPin(),
                o.voidReason(),
                o.createdAt(),
                o.paidAt(),
                o.voidedAt(),
                o.cancelledAt(),
                o.items() == null ? List.of() : o.items().stream().map(OrderItemResponse::from).toList()
        );
    }
}
