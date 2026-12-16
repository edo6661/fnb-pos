package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.request.TableRequest;
import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.TableResponse;
import com.kopinusa.pos.delivery.http.middleware.security.AuthenticatedUser;
import com.kopinusa.pos.domain.model.DiningTable;
import com.kopinusa.pos.usecase.master.TableUseCase;
import com.kopinusa.pos.usecase.security.BranchGuard;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tables")
public class TableController {

    private final TableUseCase tableUseCase;
    private final BranchGuard branchGuard;

    public TableController(TableUseCase tableUseCase, BranchGuard branchGuard) {
        this.tableUseCase = tableUseCase;
        this.branchGuard = branchGuard;
    }

    @GetMapping
    public ApiResponse<List<TableResponse>> listTables(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(defaultValue = "false") boolean activeOnly,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        List<TableResponse> tables = tableUseCase.listTables(branchId, activeOnly)
                .stream()
                .map(TableResponse::from)
                .toList();
        return ApiResponse.ok("Tables retrieved", tables);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<TableResponse> createTable(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @Valid @RequestBody TableRequest request
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        DiningTable created = tableUseCase.createTable(
                branchId,
                request.code(),
                request.name(),
                request.capacity() == null ? 4 : request.capacity(),
                request.active() == null || request.active()
        );
        return ApiResponse.ok("Table created", TableResponse.from(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<TableResponse> updateTable(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID id,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @Valid @RequestBody TableRequest request
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        DiningTable updated = tableUseCase.updateTable(
                branchId,
                id,
                request.code(),
                request.name(),
                request.capacity() == null ? 4 : request.capacity(),
                request.active() == null || request.active()
        );
        return ApiResponse.ok("Table updated", TableResponse.from(updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<Void> deleteTable(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID id,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        tableUseCase.deleteTable(branchId, id);
        return ApiResponse.ok("Table archived", null);
    }

    private UUID resolveOperationalBranch(AuthenticatedUser principal, String branchHeader, String branchParam) {
        String requestedBranch = branchHeader != null && !branchHeader.isBlank() ? branchHeader : branchParam;
        return branchGuard.requireOperationalBranch(principal.role(), principal.assignedBranchId(), requestedBranch);
    }
}
