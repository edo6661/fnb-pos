package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.request.CashCheckoutRequest;
import com.kopinusa.pos.delivery.http.dto.request.CreateOrderRequest;
import com.kopinusa.pos.delivery.http.dto.request.MoveTableRequest;
import com.kopinusa.pos.delivery.http.dto.request.QrisWebhookRequest;
import com.kopinusa.pos.delivery.http.dto.request.SimulateQrisPaymentRequest;
import com.kopinusa.pos.delivery.http.dto.request.VerifySupervisorPinRequest;
import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.CrossSellResponse;
import com.kopinusa.pos.delivery.http.dto.response.OrderResponse;
import com.kopinusa.pos.delivery.http.dto.response.QrisInitResponse;
import com.kopinusa.pos.delivery.http.dto.response.QrisWebhookResponse;
import com.kopinusa.pos.delivery.http.middleware.security.AuthenticatedUser;
import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.usecase.pos.PosOrderUseCase;
import com.kopinusa.pos.usecase.pos.PosOrderUseCase.CreateOrderCommand;
import com.kopinusa.pos.usecase.pos.PosOrderUseCase.CreateOrderItemCommand;
import com.kopinusa.pos.usecase.pos.PosOrderUseCase.QrisInitiationResult;
import com.kopinusa.pos.usecase.pos.QrisWebhookUseCase;
import com.kopinusa.pos.usecase.pos.QrisWebhookUseCase.QrisWebhookCommand;
import com.kopinusa.pos.usecase.pos.QrisWebhookUseCase.QrisWebhookResult;
import com.kopinusa.pos.usecase.security.BranchGuard;
import com.kopinusa.pos.usecase.security.SupervisorPinVerifier;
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
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/pos")
public class PosOrderController {

    private static final String SIMULATED_EVENT = "PAYMENT_SUCCESS";

    private final PosOrderUseCase posOrderUseCase;
    private final QrisWebhookUseCase qrisWebhookUseCase;
    private final BranchGuard branchGuard;
    private final SupervisorPinVerifier supervisorPinVerifier;
    private final ObjectMapper objectMapper;

    public PosOrderController(
            PosOrderUseCase posOrderUseCase,
            QrisWebhookUseCase qrisWebhookUseCase,
            BranchGuard branchGuard,
            SupervisorPinVerifier supervisorPinVerifier,
            ObjectMapper objectMapper
    ) {
        this.posOrderUseCase = posOrderUseCase;
        this.qrisWebhookUseCase = qrisWebhookUseCase;
        this.branchGuard = branchGuard;
        this.supervisorPinVerifier = supervisorPinVerifier;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/orders")
    public ApiResponse<List<OrderResponse>> listOrders(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(required = false) OrderStatus status,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        List<OrderResponse> orders = posOrderUseCase.listOrders(branchId, status).stream()
                .map(OrderResponse::from)
                .toList();
        return ApiResponse.ok("Orders retrieved", orders);
    }

    @GetMapping("/orders/{id}")
    public ApiResponse<OrderResponse> getOrder(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID id,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        Order order = posOrderUseCase.getOrder(branchId, id);
        return ApiResponse.ok("Order retrieved", OrderResponse.from(order));
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OrderResponse> createOrder(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @Valid @RequestBody CreateOrderRequest request
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        CreateOrderCommand command = new CreateOrderCommand(
                request.orderType(),
                request.tableId(),
                request.discountPercent() == null ? 0 : request.discountPercent(),
                request.supervisorPin(),
                request.paymentMethod(),
                request.amountTendered(),
                request.items().stream()
                        .map(i -> new CreateOrderItemCommand(i.productId(), i.qty(), i.modifierIds(), i.notes()))
                        .toList()
        );
        Order created = posOrderUseCase.createOrder(branchId, principal.userId(), command);
        return ApiResponse.ok("Order created", OrderResponse.from(created));
    }

    @PostMapping("/orders/{id}/checkout/cash")
    public ApiResponse<OrderResponse> checkoutCash(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID id,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @Valid @RequestBody CashCheckoutRequest request
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        Order paid = posOrderUseCase.checkoutCash(branchId, principal.userId(), id, request.amountTendered());
        return ApiResponse.ok("Cash payment completed", OrderResponse.from(paid));
    }

    @PostMapping("/orders/{id}/qris")
    public ApiResponse<QrisInitResponse> initiateQris(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID id,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        QrisInitiationResult result = posOrderUseCase.initiateQris(branchId, id);
        return ApiResponse.ok("QRIS payment initiated", QrisInitResponse.from(result));
    }

    @PostMapping("/orders/{id}/qris/simulate-payment")
    public ApiResponse<QrisWebhookResponse> simulateQrisPayment(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID id,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @Valid @RequestBody SimulateQrisPaymentRequest request
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        long amount = posOrderUseCase.getOrder(branchId, id).grandTotal();
        QrisWebhookRequest callback = new QrisWebhookRequest(id, request.idempotencyKey(), SIMULATED_EVENT, amount);
        QrisWebhookResult result = qrisWebhookUseCase.simulateProviderCallback(
                branchId,
                new QrisWebhookCommand(id, request.idempotencyKey(), SIMULATED_EVENT),
                objectMapper.writeValueAsString(callback)
        );
        return ApiResponse.ok(result.message(), QrisWebhookResponse.from(result));
    }

    @PostMapping("/orders/{id}/move-table")
    public ApiResponse<OrderResponse> moveTable(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID id,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam,
            @Valid @RequestBody MoveTableRequest request
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        Order moved = posOrderUseCase.moveTable(branchId, id, request.targetTableId());
        return ApiResponse.ok("Table moved", OrderResponse.from(moved));
    }

    @PostMapping("/orders/{id}/cancel")
    public ApiResponse<OrderResponse> cancelOrder(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID id,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        Order cancelled = posOrderUseCase.cancelOrder(branchId, id);
        return ApiResponse.ok("Order cancelled", OrderResponse.from(cancelled));
    }

    @GetMapping("/cross-sell")
    public ApiResponse<List<CrossSellResponse>> getCrossSell(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam List<UUID> productIds,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam
    ) {
        UUID branchId = resolveOperationalBranch(principal, branchHeader, branchParam);
        List<CrossSellResponse> suggestions = posOrderUseCase.getCrossSell(branchId, productIds).stream()
                .map(CrossSellResponse::from)
                .toList();
        return ApiResponse.ok("Cross-sell suggestions retrieved", suggestions);
    }

    @PostMapping("/verify-pin")
    public ApiResponse<Map<String, Boolean>> verifySupervisorPin(@RequestBody(required = false) VerifySupervisorPinRequest request) {
        String pin = request == null ? null : request.pin();
        supervisorPinVerifier.verify(pin, "Supervisor PIN is required");
        return ApiResponse.ok("Supervisor PIN verified", Map.of("verified", true));
    }

    private UUID resolveOperationalBranch(
            AuthenticatedUser principal,
            String branchHeader,
            String branchParam
    ) {
        String requestedBranch = branchHeader != null && !branchHeader.isBlank() ? branchHeader : branchParam;
        return branchGuard.requireOperationalBranch(principal.role(), principal.assignedBranchId(), requestedBranch);
    }
}
