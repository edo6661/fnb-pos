package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.request.VoidOrderRequest;
import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.OrderResponse;
import com.kopinusa.pos.delivery.http.middleware.security.AuthenticatedUser;
import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.enums.PaymentMethod;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.usecase.pos.OrderHistoryAndVoidUseCase;
import com.kopinusa.pos.usecase.security.BranchGuard;
import com.kopinusa.pos.usecase.security.BranchGuard.BranchContext;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderHistoryAndVoidUseCase orderHistoryAndVoidUseCase;
    private final BranchGuard branchGuard;

    public OrderController(OrderHistoryAndVoidUseCase orderHistoryAndVoidUseCase, BranchGuard branchGuard) {
        this.orderHistoryAndVoidUseCase = orderHistoryAndVoidUseCase;
        this.branchGuard = branchGuard;
    }

    @GetMapping
    public ApiResponse<List<OrderResponse>> listOrders(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String search
    ) {
        String requested = branchParam != null && !branchParam.isBlank() ? branchParam : branchHeader;
        BranchContext context = branchGuard.resolveMonitoringBranch(principal.role(), principal.assignedBranchId(), requested);
        List<OrderResponse> orders = orderHistoryAndVoidUseCase
                .listOrders(context.branchId(), status, paymentMethod, fromDate, toDate, search)
                .stream()
                .map(OrderResponse::from)
                .toList();
        return ApiResponse.ok("Orders retrieved", orders);
    }

    @GetMapping("/{id}")
    public ApiResponse<OrderResponse> getOrder(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID id,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam
    ) {
        String requested = branchParam != null && !branchParam.isBlank() ? branchParam : branchHeader;
        BranchContext context = branchGuard.resolveMonitoringBranch(principal.role(), principal.assignedBranchId(), requested);
        Order order = orderHistoryAndVoidUseCase.getOrder(context.branchId(), id);
        return ApiResponse.ok("Order retrieved", OrderResponse.from(order));
    }

    @PostMapping("/{id}/void")
    public ApiResponse<OrderResponse> voidOrder(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID id,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @Valid @RequestBody VoidOrderRequest request
    ) {
        String requested = branchParam != null && !branchParam.isBlank() ? branchParam : branchHeader;
        BranchContext context = branchGuard.resolveMonitoringBranch(principal.role(), principal.assignedBranchId(), requested);
        Order voided = orderHistoryAndVoidUseCase.voidOrder(
                context.branchId(),
                principal.userId(),
                principal.role(),
                id,
                request.supervisorPin(),
                request.voidReason()
        );
        return ApiResponse.ok("Order voided", OrderResponse.from(voided));
    }
}
