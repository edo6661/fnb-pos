package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.middleware.security.AuthenticatedUser;
import com.kopinusa.pos.usecase.analytics.DashboardAnalyticsUseCase;
import com.kopinusa.pos.usecase.analytics.ReportExportUseCase;
import com.kopinusa.pos.usecase.security.BranchGuard;
import com.kopinusa.pos.usecase.security.BranchGuard.BranchContext;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@RestController
@RequestMapping("/api/v1/reports/export")
public class ReportExportController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );
    private static final DateTimeFormatter FILE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final ReportExportUseCase reportExportUseCase;
    private final BranchGuard branchGuard;

    public ReportExportController(ReportExportUseCase reportExportUseCase, BranchGuard branchGuard) {
        this.reportExportUseCase = reportExportUseCase;
        this.branchGuard = branchGuard;
    }

    @GetMapping("/excel")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<byte[]> exportExcel(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Integer days
    ) {
        String requested = branchParam != null && !branchParam.isBlank() ? branchParam : branchHeader;
        BranchContext context = branchGuard.resolveMonitoringBranch(principal.role(), principal.assignedBranchId(), requested);
        byte[] bytes = reportExportUseCase.exportExcel(context.branchId(), fromDate, toDate, days);
        String filename = "kopinusa-profit-report-" + LocalDate.now(DashboardAnalyticsUseCase.WIB_ZONE).format(FILE_DATE_FMT) + ".xlsx";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(XLSX_MEDIA_TYPE);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    @GetMapping("/pdf")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<byte[]> exportPdf(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Integer days
    ) {
        String requested = branchParam != null && !branchParam.isBlank() ? branchParam : branchHeader;
        BranchContext context = branchGuard.resolveMonitoringBranch(principal.role(), principal.assignedBranchId(), requested);
        byte[] bytes = reportExportUseCase.exportPdf(context.branchId(), fromDate, toDate, days);
        String filename = "kopinusa-profit-report-" + LocalDate.now(DashboardAnalyticsUseCase.WIB_ZONE).format(FILE_DATE_FMT) + ".pdf";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }
}
