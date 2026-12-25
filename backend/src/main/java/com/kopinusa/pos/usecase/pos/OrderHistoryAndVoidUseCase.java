package com.kopinusa.pos.usecase.pos;

import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.enums.PaymentMethod;
import com.kopinusa.pos.domain.enums.ShiftStatus;
import com.kopinusa.pos.domain.enums.StockMutationType;
import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.domain.exception.BusinessRuleException;
import com.kopinusa.pos.domain.exception.ForbiddenException;
import com.kopinusa.pos.domain.exception.ResourceNotFoundException;
import com.kopinusa.pos.domain.model.AuditLog;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.domain.model.OrderItem;
import com.kopinusa.pos.domain.model.Shift;
import com.kopinusa.pos.domain.model.StockMutation;
import com.kopinusa.pos.domain.repository.AuditLogRepository;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.BranchStockRepository;
import com.kopinusa.pos.domain.repository.OrderRepository;
import com.kopinusa.pos.domain.repository.ShiftRepository;
import com.kopinusa.pos.domain.repository.StockMutationRepository;
import com.kopinusa.pos.usecase.security.SupervisorPinVerifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class OrderHistoryAndVoidUseCase {

    private static final ZoneId WIB_ZONE = ZoneId.of("Asia/Jakarta");

    private final OrderRepository orderRepository;
    private final ShiftRepository shiftRepository;
    private final BranchRepository branchRepository;
    private final BranchStockRepository branchStockRepository;
    private final StockMutationRepository stockMutationRepository;
    private final AuditLogRepository auditLogRepository;
    private final SupervisorPinVerifier supervisorPinVerifier;

    public OrderHistoryAndVoidUseCase(
            OrderRepository orderRepository,
            ShiftRepository shiftRepository,
            BranchRepository branchRepository,
            BranchStockRepository branchStockRepository,
            StockMutationRepository stockMutationRepository,
            AuditLogRepository auditLogRepository,
            SupervisorPinVerifier supervisorPinVerifier
    ) {
        this.orderRepository = orderRepository;
        this.shiftRepository = shiftRepository;
        this.branchRepository = branchRepository;
        this.branchStockRepository = branchStockRepository;
        this.stockMutationRepository = stockMutationRepository;
        this.auditLogRepository = auditLogRepository;
        this.supervisorPinVerifier = supervisorPinVerifier;
    }

    @Transactional(readOnly = true)
    public List<Order> listOrders(
            UUID branchIdOrNull,
            OrderStatus status,
            PaymentMethod paymentMethod,
            LocalDate fromDateWib,
            LocalDate toDateWib,
            String search
    ) {
        Instant from = fromDateWib != null ? fromDateWib.atStartOfDay(WIB_ZONE).toInstant() : null;
        Instant to = toDateWib != null ? toDateWib.plusDays(1).atStartOfDay(WIB_ZONE).toInstant().minusNanos(1) : null;
        return orderRepository.findOrdersFiltered(branchIdOrNull, status, paymentMethod, from, to, search);
    }

    @Transactional(readOnly = true)
    public Order getOrder(UUID branchIdOrNull, UUID orderId) {
        Order order = orderRepository.findByIdWithItems(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found"));
        if (branchIdOrNull != null && !order.branchId().equals(branchIdOrNull)) {
            throw new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found");
        }
        return order;
    }

    @Transactional
    public Order voidOrder(
            UUID branchIdOrNull,
            UUID actorUserId,
            UserRole actorRole,
            UUID orderId,
            String supervisorPin,
            String voidReason
    ) {
        if (voidReason == null || voidReason.isBlank()) {
            throw new BusinessRuleException("VOID_REASON_REQUIRED", "Void reason is required");
        }
        String cleanReason = voidReason.trim();

        UUID approverUserId = supervisorPinVerifier.verify(
                supervisorPin,
                "Supervisor PIN is required to void a transaction"
        );

        // lock before reading, so a second void of the same order sees VOIDED
        orderRepository.findBranchIdByOrderId(orderId).ifPresent(branchRepository::lockForUpdate);
        Order order = getOrder(branchIdOrNull, orderId);
        if (order.status() != OrderStatus.PAID) {
            throw new BusinessRuleException(
                    "INVALID_ORDER_STATE",
                    "Only PAID orders can be voided"
            );
        }

        Shift shift = shiftRepository.findById(order.shiftId())
                .orElseThrow(() -> new ResourceNotFoundException("SHIFT_NOT_FOUND", "Shift not found"));

        if (actorRole == UserRole.CASHIER && shift.status() != ShiftStatus.OPEN) {
            throw new ForbiddenException(
                    "VOID_CLOSED_SHIFT_FORBIDDEN",
                    "Cashiers can only void transactions within the active open shift"
            );
        }

        Instant now = Instant.now();

        // restore branch stock and record immutable VOID_RETURN mutations
        List<StockMutation> returnMutations = new ArrayList<>();
        for (OrderItem item : order.items()) {
            int stockBefore = branchStockRepository.findStockQty(order.branchId(), item.productId()).orElse(0);
            branchStockRepository.ensureStockRow(order.branchId(), item.productId(), 0);
            branchStockRepository.addStock(order.branchId(), item.productId(), item.qty());
            int stockAfter = stockBefore + item.qty();
            returnMutations.add(new StockMutation(
                    null,
                    order.branchId(),
                    item.productId(),
                    actorUserId,
                    StockMutationType.VOID_RETURN,
                    item.qty(),
                    stockBefore,
                    stockAfter,
                    item.unitCostPrice(),
                    order.orderNumber(),
                    "Void return: " + cleanReason,
                    now
            ));
        }
        stockMutationRepository.saveAll(returnMutations);

        // cash vs qris impact: only CASH void reduces shift expected_cash
        if (order.paymentMethod() == PaymentMethod.CASH) {
            long updatedExpected = shift.expectedCash() - order.grandTotal();
            Long updatedVariance = shift.actualCash() != null
                    ? Long.valueOf(shift.actualCash() - updatedExpected)
                    : shift.variance();
            shiftRepository.save(new Shift(
                    shift.id(),
                    shift.branchId(),
                    shift.cashierId(),
                    shift.status(),
                    shift.openingCash(),
                    updatedExpected,
                    shift.actualCash(),
                    updatedVariance,
                    shift.notes(),
                    shift.openedAt(),
                    shift.closedAt()
            ));
        }

        Order voidedOrder = orderRepository.save(new Order(
                order.id(),
                order.branchId(),
                order.shiftId(),
                order.cashierId(),
                order.tableId(),
                order.orderNumber(),
                order.orderType(),
                OrderStatus.VOIDED,
                order.paymentMethod(),
                order.subtotal(),
                order.discountPercent(),
                order.discountAmount(),
                order.netSubtotal(),
                order.serviceCharge(),
                order.taxAmount(),
                order.grandTotal(),
                order.amountTendered(),
                order.changeAmount(),
                order.discountApprovedBy(),
                cleanReason,
                actorUserId,
                approverUserId,
                true,
                order.createdAt(),
                now,
                order.paidAt(),
                now,
                order.cancelledAt(),
                order.items()
        ));

        String beforeJson = String.format(
                "{\"status\":\"PAID\",\"paymentMethod\":\"%s\",\"grandTotal\":%d}",
                order.paymentMethod(), order.grandTotal()
        );
        String afterJson = String.format(
                "{\"status\":\"VOIDED\",\"paymentMethod\":\"%s\",\"grandTotal\":%d}",
                order.paymentMethod(), order.grandTotal()
        );

        auditLogRepository.save(new AuditLog(
                null,
                order.branchId(),
                AuditEventType.VOID_TRANSACTION,
                actorUserId,
                approverUserId,
                order.orderNumber(),
                cleanReason,
                beforeJson,
                afterJson,
                now
        ));

        return voidedOrder;
    }
}
