package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.enums.ShiftStatus;
import com.kopinusa.pos.domain.model.Shift;
import com.kopinusa.pos.usecase.shift.ShiftUseCase.ShiftSummary;

import java.time.Instant;
import java.util.UUID;

public record ShiftResponse(
        UUID id,
        UUID branchId,
        String branchName,
        UUID cashierId,
        String cashierName,
        ShiftStatus status,
        long openingCash,
        long expectedCash,
        Long actualCash,
        Long variance,
        long paidCashSales,
        long voidedCashSales,
        long qrisSales,
        String notes,
        Instant openedAt,
        Instant closedAt
) {
    public static ShiftResponse from(ShiftSummary summary) {
        Shift s = summary.shift();
        return new ShiftResponse(
                s.id(),
                s.branchId(),
                summary.branchName(),
                s.cashierId(),
                summary.cashierName(),
                s.status(),
                s.openingCash(),
                s.expectedCash(),
                s.actualCash(),
                s.variance(),
                summary.paidCashSales(),
                summary.voidedCashSales(),
                summary.qrisSales(),
                s.notes(),
                s.openedAt(),
                s.closedAt()
        );
    }
}
