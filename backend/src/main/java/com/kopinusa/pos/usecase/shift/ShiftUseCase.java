package com.kopinusa.pos.usecase.shift;

import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.enums.PaymentMethod;
import com.kopinusa.pos.domain.enums.ShiftStatus;
import com.kopinusa.pos.domain.exception.BusinessRuleException;
import com.kopinusa.pos.domain.exception.ConflictException;
import com.kopinusa.pos.domain.exception.ResourceNotFoundException;
import com.kopinusa.pos.domain.model.AuditLog;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.DiningTable;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.domain.model.Shift;
import com.kopinusa.pos.domain.model.User;
import com.kopinusa.pos.domain.repository.AuditLogRepository;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.DiningTableRepository;
import com.kopinusa.pos.domain.repository.OrderRepository;
import com.kopinusa.pos.domain.repository.ShiftRepository;
import com.kopinusa.pos.domain.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class ShiftUseCase {

    private final ShiftRepository shiftRepository;
    private final OrderRepository orderRepository;
    private final DiningTableRepository diningTableRepository;
    private final AuditLogRepository auditLogRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;

    public ShiftUseCase(
            ShiftRepository shiftRepository,
            OrderRepository orderRepository,
            DiningTableRepository diningTableRepository,
            AuditLogRepository auditLogRepository,
            BranchRepository branchRepository,
            UserRepository userRepository
    ) {
        this.shiftRepository = shiftRepository;
        this.orderRepository = orderRepository;
        this.diningTableRepository = diningTableRepository;
        this.auditLogRepository = auditLogRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
    }

    public record ShiftSummary(
            Shift shift,
            String branchName,
            String cashierName,
            long paidCashSales,
            long voidedCashSales,
            long qrisSales
    ) {
    }

    public record OccupiedTableBlocker(
            UUID orderId,
            String orderNumber,
            UUID tableId,
            String tableName
    ) {
    }

    @Transactional
    public ShiftSummary openShift(UUID branchId, UUID cashierId, long openingCash, String notes) {
        if (openingCash < 0) {
            throw new BusinessRuleException("INVALID_OPENING_CASH", "Opening cash must be zero or positive");
        }
        branchRepository.lockForUpdate(branchId);
        if (shiftRepository.findOpenByBranchId(branchId).isPresent()) {
            throw new ConflictException("SHIFT_ALREADY_OPEN", "An open shift already exists for this branch");
        }
        Instant now = Instant.now();
        Shift created = shiftRepository.save(new Shift(
                null,
                branchId,
                cashierId,
                ShiftStatus.OPEN,
                openingCash,
                openingCash,
                null,
                null,
                notes,
                now,
                null
        ));
        return enrichShift(created);
    }

    @Transactional(readOnly = true)
    public Optional<ShiftSummary> getCurrentShift(UUID branchId) {
        return shiftRepository.findOpenByBranchId(branchId).map(this::enrichShift);
    }

    @Transactional(readOnly = true)
    public List<ShiftSummary> listShifts(UUID branchIdOrNull) {
        List<Shift> shifts = shiftRepository.findAllOrdered(branchIdOrNull);
        Map<UUID, String> branchNames = loadBranchNames();
        Map<UUID, String> userNames = new HashMap<>();
        return shifts.stream()
                .map(s -> enrichShiftWithCaches(s, branchNames, userNames))
                .toList();
    }

    @Transactional
    public ShiftSummary closeShift(UUID branchId, UUID actorUserId, UUID shiftId, long actualCash, String notes) {
        if (actualCash < 0) {
            throw new BusinessRuleException("INVALID_ACTUAL_CASH", "Actual cash must be zero or positive");
        }
        branchRepository.lockForUpdate(branchId);
        Shift shift = shiftRepository.findById(shiftId)
                .filter(s -> s.branchId().equals(branchId))
                .orElseThrow(() -> new ResourceNotFoundException("SHIFT_NOT_FOUND", "Shift not found"));

        if (shift.status() != ShiftStatus.OPEN) {
            throw new ConflictException("SHIFT_ALREADY_CLOSED", "Shift is already closed");
        }

        // block closing while a bill is still unpaid; a QRIS payment may land after the drawer is counted
        List<Order> openBills = new ArrayList<>(orderRepository.findByBranchIdAndStatusOrdered(branchId, OrderStatus.OPEN_BILL));
        openBills.addAll(orderRepository.findByBranchIdAndStatusOrdered(branchId, OrderStatus.PENDING_PAYMENT));
        if (!openBills.isEmpty()) {
            Map<UUID, String> tableNames = new HashMap<>();
            for (DiningTable table : diningTableRepository.findByBranchIdOrdered(branchId, true)) {
                tableNames.put(table.id(), table.name());
            }
            List<OccupiedTableBlocker> blockers = openBills.stream()
                    .map(o -> new OccupiedTableBlocker(
                            o.id(),
                            o.orderNumber(),
                            o.tableId(),
                            o.tableId() != null ? tableNames.getOrDefault(o.tableId(), "Table") : "Take Away"
                    ))
                    .toList();
            throw new ConflictException(
                    "OPEN_BILLS_EXIST",
                    "Cannot close shift while open bills exist",
                    Map.of("openBillCount", blockers.size(), "occupiedTables", blockers)
            );
        }

        ShiftCashTotals totals = computeCashTotals(shiftId);
        // expected_cash = opening_cash + paid_cash_sales (net of already-voided orders)
        long expectedCash = shift.openingCash() + totals.paidCashSales();
        long variance = actualCash - expectedCash;
        Instant now = Instant.now();

        Shift closed = shiftRepository.save(new Shift(
                shift.id(),
                shift.branchId(),
                shift.cashierId(),
                ShiftStatus.CLOSED,
                shift.openingCash(),
                expectedCash,
                actualCash,
                variance,
                notes != null ? notes : shift.notes(),
                shift.openedAt(),
                now
        ));

        if (variance != 0) {
            String reason = (notes != null && !notes.isBlank()) ? notes.trim() : "Shift blind cash reconciliation variance";
            String beforeJson = String.format(
                    "{\"openingCash\":%d,\"paidCashSales\":%d,\"voidedCashSales\":%d,\"expectedCash\":%d}",
                    shift.openingCash(), totals.paidCashSales(), totals.voidedCashSales(), expectedCash
            );
            String afterJson = String.format(
                    "{\"actualCash\":%d,\"variance\":%d}",
                    actualCash, variance
            );
            auditLogRepository.save(new AuditLog(
                    null,
                    branchId,
                    AuditEventType.SHIFT_VARIANCE,
                    actorUserId,
                    null,
                    closed.id().toString(),
                    reason,
                    beforeJson,
                    afterJson,
                    now
            ));
        }

        return enrichShift(closed);
    }

    private ShiftSummary enrichShift(Shift shift) {
        return enrichShiftWithCaches(shift, loadBranchNames(), new HashMap<>());
    }

    private ShiftSummary enrichShiftWithCaches(
            Shift shift,
            Map<UUID, String> branchNames,
            Map<UUID, String> userNames
    ) {
        String branchName = branchNames.getOrDefault(shift.branchId(), "");
        String cashierName = userNames.computeIfAbsent(
                shift.cashierId(),
                id -> userRepository.findById(id).map(User::fullName).orElse("")
        );
        ShiftCashTotals totals = computeCashTotals(shift.id());
        return new ShiftSummary(
                shift,
                branchName,
                cashierName,
                totals.paidCashSales(),
                totals.voidedCashSales(),
                totals.qrisSales()
        );
    }

    private ShiftCashTotals computeCashTotals(UUID shiftId) {
        List<Order> shiftOrders = orderRepository.findByShiftId(shiftId);
        long paidCash = 0L;
        long voidedCash = 0L;
        long qrisSales = 0L;
        for (Order o : shiftOrders) {
            if (o.paymentMethod() == PaymentMethod.CASH) {
                if (o.status() == OrderStatus.PAID) {
                    paidCash += o.grandTotal();
                } else if (o.status() == OrderStatus.VOIDED) {
                    voidedCash += o.grandTotal();
                }
            } else if (o.paymentMethod() == PaymentMethod.QRIS && o.status() == OrderStatus.PAID) {
                qrisSales += o.grandTotal();
            }
        }
        return new ShiftCashTotals(paidCash, voidedCash, qrisSales);
    }

    private Map<UUID, String> loadBranchNames() {
        Map<UUID, String> map = new HashMap<>();
        for (Branch b : branchRepository.findAll()) {
            map.put(b.id(), b.name());
        }
        return map;
    }

    private record ShiftCashTotals(long paidCashSales, long voidedCashSales, long qrisSales) {
    }
}
