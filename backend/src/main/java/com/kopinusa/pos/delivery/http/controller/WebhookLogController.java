package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.PagedResponse;
import com.kopinusa.pos.delivery.http.dto.response.WebhookLogResponse;
import com.kopinusa.pos.delivery.http.middleware.security.AuthenticatedUser;
import com.kopinusa.pos.domain.enums.WebhookSignatureStatus;
import com.kopinusa.pos.domain.model.PagedData;
import com.kopinusa.pos.usecase.security.BranchGuard;
import com.kopinusa.pos.usecase.security.BranchGuard.BranchContext;
import com.kopinusa.pos.usecase.webhook.WebhookLogUseCase;
import com.kopinusa.pos.usecase.webhook.WebhookLogUseCase.EnrichedWebhookLog;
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
@RequestMapping("/api/v1/webhook-logs")
public class WebhookLogController {

    private final WebhookLogUseCase webhookLogUseCase;
    private final BranchGuard branchGuard;

    public WebhookLogController(WebhookLogUseCase webhookLogUseCase, BranchGuard branchGuard) {
        this.webhookLogUseCase = webhookLogUseCase;
        this.branchGuard = branchGuard;
    }

    @GetMapping
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<PagedResponse<WebhookLogResponse>> listWebhookLogs(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @RequestParam(required = false) WebhookSignatureStatus signatureStatus,
            @RequestParam(required = false) Boolean duplicate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        String requested = branchParam != null && !branchParam.isBlank() ? branchParam : branchHeader;
        BranchContext context = branchGuard.resolveMonitoringBranch(principal.role(), principal.assignedBranchId(), requested);
        PagedData<EnrichedWebhookLog> paged = webhookLogUseCase.listWebhookLogs(
                context.branchId(),
                signatureStatus,
                duplicate,
                fromDate,
                toDate,
                page,
                size
        );
        return ApiResponse.ok("Webhook logs retrieved", PagedResponse.from(paged, WebhookLogResponse::from));
    }
}
