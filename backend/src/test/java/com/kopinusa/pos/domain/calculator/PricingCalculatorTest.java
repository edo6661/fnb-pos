package com.kopinusa.pos.domain.calculator;

import com.kopinusa.pos.domain.calculator.PricingCalculator.LineItemInput;
import com.kopinusa.pos.domain.calculator.PricingCalculator.PricingBreakdown;
import com.kopinusa.pos.domain.calculator.PricingCalculator.PricingInput;
import com.kopinusa.pos.domain.enums.OrderType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PricingCalculatorTest {

    @Test
    void calculatesDineInWithStepByStepMathRound() {
        // (28000 + 6000) * 1 + (26000 + 0) * 2 = 34000 + 52000 = 86000
        // discount 10% = 8600 -> net = 77400
        // service charge 5% = 3870 -> (77400 + 3870) = 81270
        // pb1 10% = 8127 -> grandTotal = 89397
        PricingBreakdown breakdown = PricingCalculator.calculate(new PricingInput(
                OrderType.DINE_IN,
                10,
                List.of(
                        new LineItemInput(28_000L, 6_000L, 1),
                        new LineItemInput(26_000L, 0L, 2)
                )
        ));

        assertEquals(86_000L, breakdown.subtotal());
        assertEquals(8_600L, breakdown.discountAmount());
        assertEquals(77_400L, breakdown.netSubtotal());
        assertEquals(3_870L, breakdown.serviceCharge());
        assertEquals(8_127L, breakdown.taxAmount());
        assertEquals(89_397L, breakdown.grandTotal());
    }

    @Test
    void calculatesOddNumbersWithPerStepIntegerRounding() {
        // subtotal = 33333
        // discount 15% = round(4999.95) = 5000 -> net = 28333
        // service charge 5% = round(1416.65) = 1417 -> base = 29750
        // pb1 10% = round(2975.0) = 2975 -> grandTotal = 32725
        PricingBreakdown breakdown = PricingCalculator.calculate(new PricingInput(
                OrderType.DINE_IN,
                15,
                List.of(new LineItemInput(33_333L, 0L, 1))
        ));

        assertEquals(33_333L, breakdown.subtotal());
        assertEquals(5_000L, breakdown.discountAmount());
        assertEquals(28_333L, breakdown.netSubtotal());
        assertEquals(1_417L, breakdown.serviceCharge());
        assertEquals(2_975L, breakdown.taxAmount());
        assertEquals(32_725L, breakdown.grandTotal());
    }

    @Test
    void calculatesTakeAwayWithZeroServiceCharge() {
        // subtotal = 28000, discount 0% -> net = 28000, service = 0, pb1 = 2800, grandTotal = 30800
        PricingBreakdown breakdown = PricingCalculator.calculate(new PricingInput(
                OrderType.TAKE_AWAY,
                0,
                List.of(new LineItemInput(28_000L, 0L, 1))
        ));

        assertEquals(28_000L, breakdown.subtotal());
        assertEquals(0L, breakdown.serviceCharge());
        assertEquals(2_800L, breakdown.taxAmount());
        assertEquals(30_800L, breakdown.grandTotal());
    }

    @Test
    void requiresSupervisorPinOnlyAboveFifteenPercent() {
        assertFalse(PricingCalculator.requiresSupervisorPin(0));
        assertFalse(PricingCalculator.requiresSupervisorPin(15));
        assertTrue(PricingCalculator.requiresSupervisorPin(16));
        assertTrue(PricingCalculator.requiresSupervisorPin(50));
    }
}
