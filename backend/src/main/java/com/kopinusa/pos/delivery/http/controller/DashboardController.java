package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.DashboardSummaryResponse;
import com.kopinusa.pos.delivery.http.middleware.security.AuthenticatedUser;
import com.kopinusa.pos.usecase.analytics.DashboardAnalyticsUseCase;
import com.kopinusa.pos.usecase.security.BranchGuard;
import com.kopinusa.pos.usecase.security.BranchGuard.BranchContext;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    private final DashboardAnalyticsUseCase dashboardAnalyticsUseCase;
    private final BranchGuard branchGuard;

    public DashboardController(DashboardAnalyticsUseCase dashboardAnalyticsUseCase, BranchGuard branchGuard) {
        this.dashboardAnalyticsUseCase = dashboardAnalyticsUseCase;
        this.branchGuard = branchGuard;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<DashboardSummaryResponse> getSummary(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Integer days
    ) {
        String requested = branchParam != null && !branchParam.isBlank() ? branchParam : branchHeader;
        BranchContext context = branchGuard.resolveMonitoringBranch(principal.role(), principal.assignedBranchId(), requested);
        DashboardSummaryResponse response = DashboardSummaryResponse.from(
                dashboardAnalyticsUseCase.getSummary(context.branchId(), fromDate, toDate, days)
        );
        return ApiResponse.ok("Dashboard summary retrieved", response);
    }
}
