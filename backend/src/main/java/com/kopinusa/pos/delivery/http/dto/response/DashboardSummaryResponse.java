package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator.AnomalySignal;
import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator.BranchBreakdown;
import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator.DailyProfitPoint;
import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator.DashboardSummaryData;
import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator.KpiMetrics;
import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator.MenuPerformance;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DashboardSummaryResponse(
        PeriodInfo period,
        KpiMetrics kpis,
        List<DailyProfitPoint> dailyTrend,
        List<BranchBreakdown> branchBreakdown,
        List<MenuPerformance> topItems,
        List<MenuPerformance> slowItems,
        AnomalySignal anomalySignal
) {
    public record PeriodInfo(
            LocalDate fromDate,
            LocalDate toDate,
            int days,
            String timezone,
            boolean allBranches,
            UUID branchId,
            String branchName
    ) {
    }

    public static DashboardSummaryResponse from(DashboardSummaryData data) {
        return new DashboardSummaryResponse(
                new PeriodInfo(
                        data.fromDate(),
                        data.toDate(),
                        data.days(),
                        "Asia/Jakarta",
                        data.allBranches(),
                        data.branchId(),
                        data.branchName()
                ),
                data.kpis(),
                data.dailyTrend(),
                data.branchBreakdown(),
                data.topItems(),
                data.slowItems(),
                data.anomalySignal()
        );
    }
}
