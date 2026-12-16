package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.request.RestockRequest;
import com.kopinusa.pos.delivery.http.dto.request.StockOpnameRequest;
import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.InventoryStockResponse;
import com.kopinusa.pos.delivery.http.dto.response.StockMutationResponse;
import com.kopinusa.pos.delivery.http.dto.response.StockOpnameResponse;
import com.kopinusa.pos.delivery.http.middleware.security.AuthenticatedUser;
import com.kopinusa.pos.domain.enums.StockMutationType;
import com.kopinusa.pos.usecase.inventory.InventoryUseCase;
import com.kopinusa.pos.usecase.inventory.InventoryUseCase.OpnameItemCommand;
import com.kopinusa.pos.usecase.security.BranchGuard;
import com.kopinusa.pos.usecase.security.BranchGuard.BranchContext;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    private final InventoryUseCase inventoryUseCase;
    private final BranchGuard branchGuard;

    public InventoryController(InventoryUseCase inventoryUseCase, BranchGuard branchGuard) {
        this.inventoryUseCase = inventoryUseCase;
        this.branchGuard = branchGuard;
    }

    @GetMapping("/stocks")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<List<InventoryStockResponse>> listStocks(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @RequestParam(defaultValue = "false") boolean lowStockOnly,
            @RequestParam(required = false) String search
    ) {
        String requested = branchParam != null && !branchParam.isBlank() ? branchParam : branchHeader;
        BranchContext context = branchGuard.resolveMonitoringBranch(principal.role(), principal.assignedBranchId(), requested);
        List<InventoryStockResponse> stocks = inventoryUseCase
                .listStocks(context.branchId(), lowStockOnly, search)
                .stream()
                .map(InventoryStockResponse::from)
                .toList();
        return ApiResponse.ok("Inventory stocks retrieved", stocks);
    }

    @GetMapping("/mutations")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<List<StockMutationResponse>> listMutations(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @RequestParam(required = false) UUID productId,
            @RequestParam(required = false) StockMutationType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        String requested = branchParam != null && !branchParam.isBlank() ? branchParam : branchHeader;
        BranchContext context = branchGuard.resolveMonitoringBranch(principal.role(), principal.assignedBranchId(), requested);
        List<StockMutationResponse> mutations = inventoryUseCase
                .listMutations(context.branchId(), productId, type, fromDate, toDate)
                .stream()
                .map(StockMutationResponse::from)
                .toList();
        return ApiResponse.ok("Stock mutations retrieved", mutations);
    }

    @PostMapping("/restock")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<StockMutationResponse> restock(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @Valid @RequestBody RestockRequest request
    ) {
        UUID branchId = branchGuard.requireOperationalBranch(principal.role(), principal.assignedBranchId(), branchHeader);
        StockMutationResponse response = StockMutationResponse.from(
                inventoryUseCase.restock(branchId, principal.userId(), request.productId(), request.qty(), request.notes())
        );
        return ApiResponse.ok("Stock restocked", response);
    }

    @PostMapping("/opname")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<StockOpnameResponse> opname(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @Valid @RequestBody StockOpnameRequest request
    ) {
        UUID branchId = branchGuard.requireOperationalBranch(principal.role(), principal.assignedBranchId(), branchHeader);
        List<OpnameItemCommand> items = request.items().stream()
                .map(i -> new OpnameItemCommand(i.productId(), i.physicalStock(), i.notes()))
                .toList();
        StockOpnameResponse response = StockOpnameResponse.from(
                inventoryUseCase.opname(branchId, principal.userId(), request.notes(), items)
        );
        return ApiResponse.ok("Stock opname recorded", response);
    }
}
