package com.kopinusa.pos.domain.calculator;

import com.kopinusa.pos.domain.enums.OrderType;

import java.util.List;

/**
 * pure domain pricing engine implementing step-by-step integer IDR rounding (Math.round)
 * with zero spring or jpa dependencies.
 */
public final class PricingCalculator {

    public static final int SUPERVISOR_PIN_DISCOUNT_THRESHOLD = 15;
    private static final double DINE_IN_SERVICE_CHARGE_RATE = 0.05;
    private static final double PB1_TAX_RATE = 0.10;

    private PricingCalculator() {
    }

    public record LineItemInput(long unitSellingPrice, long modifiersTotal, int qty) {
        public long lineTotal() {
            if (qty <= 0) {
                throw new IllegalArgumentException("Item quantity must be positive");
            }
            if (unitSellingPrice < 0 || modifiersTotal < 0) {
                throw new IllegalArgumentException("Item price and modifiers cannot be negative");
            }
            return Math.multiplyExact(Math.addExact(unitSellingPrice, modifiersTotal), qty);
        }
    }

    public record PricingInput(OrderType orderType, int discountPercent, List<LineItemInput> items) {
    }

    public record PricingBreakdown(
            long subtotal,
            int discountPercent,
            long discountAmount,
            long netSubtotal,
            long serviceCharge,
            long taxAmount,
            long grandTotal
    ) {
    }

    public static boolean requiresSupervisorPin(int discountPercent) {
        return discountPercent > SUPERVISOR_PIN_DISCOUNT_THRESHOLD;
    }

    public static PricingBreakdown calculate(PricingInput input) {
        if (input == null || input.orderType() == null || input.items() == null || input.items().isEmpty()) {
            throw new IllegalArgumentException("Pricing input and items are required");
        }
        if (input.discountPercent() < 0 || input.discountPercent() > 100) {
            throw new IllegalArgumentException("Discount percent must be between 0 and 100");
        }

        long subtotal = 0L;
        for (LineItemInput item : input.items()) {
            subtotal = Math.addExact(subtotal, item.lineTotal());
        }

        // step-by-step Math.round prevents floating-point drift across receipts and reports
        long discountAmount = Math.round(subtotal * (input.discountPercent() / 100.0d));
        long netSubtotal = subtotal - discountAmount;
        long serviceCharge = input.orderType() == OrderType.DINE_IN
                ? Math.round(netSubtotal * DINE_IN_SERVICE_CHARGE_RATE)
                : 0L;
        long taxAmount = Math.round((netSubtotal + serviceCharge) * PB1_TAX_RATE);
        long grandTotal = netSubtotal + serviceCharge + taxAmount;

        return new PricingBreakdown(
                subtotal,
                input.discountPercent(),
                discountAmount,
                netSubtotal,
                serviceCharge,
                taxAmount,
                grandTotal
        );
    }
}
