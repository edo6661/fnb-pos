package com.kopinusa.pos.usecase.pos;

import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.enums.PaymentMethod;
import com.kopinusa.pos.domain.enums.StockMutationType;
import com.kopinusa.pos.domain.enums.TableStatus;
import com.kopinusa.pos.domain.exception.BusinessRuleException;
import com.kopinusa.pos.domain.exception.ResourceNotFoundException;
import com.kopinusa.pos.domain.model.DiningTable;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.domain.model.OrderItem;
import com.kopinusa.pos.domain.model.Shift;
import com.kopinusa.pos.domain.model.StockMutation;
import com.kopinusa.pos.domain.repository.BranchStockRepository;
import com.kopinusa.pos.domain.repository.DiningTableRepository;
import com.kopinusa.pos.domain.repository.OrderRepository;
import com.kopinusa.pos.domain.repository.ShiftRepository;
import com.kopinusa.pos.domain.repository.StockMutationRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * shared atomic settlement helper used by both cash checkout and qris webhook
 * so stock deduction, SALE ledger inserts, table release, and shift expected_cash
 * never diverge or duplicate.
 */
@Component
public class PosSettlementHelper {

    private final OrderRepository orderRepository;
    private final BranchStockRepository branchStockRepository;
    private final StockMutationRepository stockMutationRepository;
    private final DiningTableRepository diningTableRepository;
    private final ShiftRepository shiftRepository;

    public PosSettlementHelper(
            OrderRepository orderRepository,
            BranchStockRepository branchStockRepository,
            StockMutationRepository stockMutationRepository,
            DiningTableRepository diningTableRepository,
            ShiftRepository shiftRepository
    ) {
        this.orderRepository = orderRepository;
        this.branchStockRepository = branchStockRepository;
        this.stockMutationRepository = stockMutationRepository;
        this.diningTableRepository = diningTableRepository;
        this.shiftRepository = shiftRepository;
    }

    public Order settleOrderAsPaid(
            Order order,
            PaymentMethod paymentMethod,
            Long amountTendered,
            Long changeAmount,
            UUID actorUserId
    ) {
        Instant now = Instant.now();

        List<StockMutation> mutations = new ArrayList<>();
        for (OrderItem item : order.items()) {
            int stockBefore = branchStockRepository.findStockQty(order.branchId(), item.productId())
                    .orElse(0);
            int updatedRows = branchStockRepository.deductStockIfSufficient(
                    order.branchId(),
                    item.productId(),
                    item.qty()
            );
            if (updatedRows == 0) {
                throw new BusinessRuleException(
                        "INSUFFICIENT_STOCK",
                        "Insufficient stock for " + item.productNameSnapshot()
                );
            }
            int stockAfter = stockBefore - item.qty();
            mutations.add(new StockMutation(
                    null,
                    order.branchId(),
                    item.productId(),
                    actorUserId,
                    StockMutationType.SALE,
                    -item.qty(),
                    stockBefore,
                    stockAfter,
                    item.unitCostPrice(),
                    order.orderNumber(),
                    "POS sale " + paymentMethod.name(),
                    now
            ));
        }
        stockMutationRepository.saveAll(mutations);

        if (order.tableId() != null) {
            releaseTable(order.tableId());
        }

        if (paymentMethod == PaymentMethod.CASH) {
            Shift shift = shiftRepository.findById(order.shiftId())
                    .orElseThrow(() -> new ResourceNotFoundException("SHIFT_NOT_FOUND", "Shift not found"));
            // shift ledger rule: add net bill grand_total, never amount_tendered
            shiftRepository.save(new Shift(
                    shift.id(),
                    shift.branchId(),
                    shift.cashierId(),
                    shift.status(),
                    shift.openingCash(),
                    shift.expectedCash() + order.grandTotal(),
                    shift.actualCash(),
                    shift.variance(),
                    shift.notes(),
                    shift.openedAt(),
                    shift.closedAt()
            ));
        }

        Order paidOrder = new Order(
                order.id(),
                order.branchId(),
                order.shiftId(),
                order.cashierId(),
                order.tableId(),
                order.orderNumber(),
                order.orderType(),
                OrderStatus.PAID,
                paymentMethod,
                order.subtotal(),
                order.discountPercent(),
                order.discountAmount(),
                order.netSubtotal(),
                order.serviceCharge(),
                order.taxAmount(),
                order.grandTotal(),
                amountTendered,
                changeAmount,
                order.discountApprovedBy(),
                order.voidReason(),
                order.voidedBy(),
                order.voidApprovedBy(),
                order.approvedByPin(),
                order.createdAt(),
                now,
                now,
                order.voidedAt(),
                order.cancelledAt(),
                order.items()
        );
        return orderRepository.save(paidOrder);
    }

    public void releaseTable(UUID tableId) {
        diningTableRepository.findById(tableId).ifPresent(table -> diningTableRepository.save(new DiningTable(
                table.id(),
                table.branchId(),
                table.code(),
                table.name(),
                table.capacity(),
                TableStatus.AVAILABLE,
                null,
                table.active(),
                table.createdAt(),
                table.updatedAt()
        )));
    }
}
