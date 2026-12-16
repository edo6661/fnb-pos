package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.AuditLogResponse;
import com.kopinusa.pos.delivery.http.middleware.security.AuthenticatedUser;
import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.usecase.audit.AuditLogUseCase;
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
import java.util.List;

@RestController
@RequestMapping("/api/v1/audit-logs")
public class AuditLogController {

    private final AuditLogUseCase auditLogUseCase;
    private final BranchGuard branchGuard;

    public AuditLogController(AuditLogUseCase auditLogUseCase, BranchGuard branchGuard) {
        this.auditLogUseCase = auditLogUseCase;
        this.branchGuard = branchGuard;
    }

    @GetMapping
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<List<AuditLogResponse>> listAuditLogs(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @RequestParam(required = false) AuditEventType eventType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        String requested = branchParam != null && !branchParam.isBlank() ? branchParam : branchHeader;
        BranchContext context = branchGuard.resolveMonitoringBranch(principal.role(), principal.assignedBranchId(), requested);
        List<AuditLogResponse> logs = auditLogUseCase
                .listAuditLogs(context.branchId(), eventType, fromDate, toDate)
                .stream()
                .map(AuditLogResponse::from)
                .toList();
        return ApiResponse.ok("Audit logs retrieved", logs);
    }
}
