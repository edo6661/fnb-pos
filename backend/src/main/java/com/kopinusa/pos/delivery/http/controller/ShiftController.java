package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.request.CloseShiftRequest;
import com.kopinusa.pos.delivery.http.dto.request.OpenShiftRequest;
import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.ShiftResponse;
import com.kopinusa.pos.delivery.http.middleware.security.AuthenticatedUser;
import com.kopinusa.pos.usecase.security.BranchGuard;
import com.kopinusa.pos.usecase.security.BranchGuard.BranchContext;
import com.kopinusa.pos.usecase.shift.ShiftUseCase;
import com.kopinusa.pos.usecase.shift.ShiftUseCase.ShiftSummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/shifts")
public class ShiftController {

    private final ShiftUseCase shiftUseCase;
    private final BranchGuard branchGuard;

    public ShiftController(ShiftUseCase shiftUseCase, BranchGuard branchGuard) {
        this.shiftUseCase = shiftUseCase;
        this.branchGuard = branchGuard;
    }

    @PostMapping("/open")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ShiftResponse> openShift(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @Valid @RequestBody OpenShiftRequest request
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        ShiftSummary summary = shiftUseCase.openShift(
                branchId,
                principal.userId(),
                request.openingCash(),
                request.notes()
        );
        return ApiResponse.ok("Shift opened", ShiftResponse.from(summary));
    }

    @GetMapping("/current")
    public ApiResponse<ShiftResponse> getCurrentShift(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        return shiftUseCase.getCurrentShift(branchId)
                .map(s -> ApiResponse.ok("Current shift retrieved", ShiftResponse.from(s)))
                .orElseGet(() -> ApiResponse.ok("No active shift", null));
    }

    @GetMapping
    public ApiResponse<List<ShiftResponse>> listShifts(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam
    ) {
        String requested = branchParam != null && !branchParam.isBlank() ? branchParam : branchHeader;
        BranchContext context = branchGuard.resolveMonitoringBranch(
                principal.role(),
                principal.assignedBranchId(),
                requested
        );
        List<ShiftResponse> shifts = shiftUseCase.listShifts(context.branchId()).stream()
                .map(ShiftResponse::from)
                .toList();
        return ApiResponse.ok("Shifts retrieved", shifts);
    }

    @PostMapping("/{id}/close")
    public ApiResponse<ShiftResponse> closeShift(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID id,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @Valid @RequestBody CloseShiftRequest request
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        ShiftSummary closed = shiftUseCase.closeShift(
                branchId,
                principal.userId(),
                id,
                request.actualCash(),
                request.notes()
        );
        return ApiResponse.ok("Shift closed", ShiftResponse.from(closed));
    }

    private UUID resolveOperationalBranch(AuthenticatedUser principal, String branchHeader, String branchParam) {
        String requested = branchParam != null && !branchParam.isBlank() ? branchParam : branchHeader;
        return branchGuard.requireOperationalBranch(principal.role(), principal.assignedBranchId(), requested);
    }
}
