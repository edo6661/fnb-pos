package com.kopinusa.pos.usecase.pos;

import com.kopinusa.pos.domain.calculator.PricingCalculator;
import com.kopinusa.pos.domain.calculator.PricingCalculator.LineItemInput;
import com.kopinusa.pos.domain.calculator.PricingCalculator.PricingBreakdown;
import com.kopinusa.pos.domain.calculator.PricingCalculator.PricingInput;
import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.enums.OrderType;
import com.kopinusa.pos.domain.enums.PaymentMethod;
import com.kopinusa.pos.domain.enums.TableStatus;
import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.domain.exception.BusinessRuleException;
import com.kopinusa.pos.domain.exception.ForbiddenException;
import com.kopinusa.pos.domain.exception.ResourceNotFoundException;
import com.kopinusa.pos.domain.model.AuditLog;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.CrossSellSuggestion;
import com.kopinusa.pos.domain.model.DiningTable;
import com.kopinusa.pos.domain.model.ModifierGroup;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.domain.model.OrderItem;
import com.kopinusa.pos.domain.model.OrderItemModifier;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.model.ProductModifier;
import com.kopinusa.pos.domain.model.Shift;
import com.kopinusa.pos.domain.model.User;
import com.kopinusa.pos.domain.repository.AuditLogRepository;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.BranchStockRepository;
import com.kopinusa.pos.domain.repository.DiningTableRepository;
import com.kopinusa.pos.domain.repository.OrderRepository;
import com.kopinusa.pos.domain.repository.ProductRepository;
import com.kopinusa.pos.domain.repository.ShiftRepository;
import com.kopinusa.pos.domain.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PosOrderUseCase {

    private static final ZoneId WIB_ZONE = ZoneId.of("Asia/Jakarta");
    private static final DateTimeFormatter ORDER_DATE_FMT = DateTimeFormatter.BASIC_ISO_DATE;

    private final OrderRepository orderRepository;
    private final ShiftRepository shiftRepository;
    private final BranchRepository branchRepository;
    private final DiningTableRepository diningTableRepository;
    private final ProductRepository productRepository;
    private final BranchStockRepository branchStockRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final PosSettlementHelper settlementHelper;

    public PosOrderUseCase(
            OrderRepository orderRepository,
            ShiftRepository shiftRepository,
            BranchRepository branchRepository,
            DiningTableRepository diningTableRepository,
            ProductRepository productRepository,
            BranchStockRepository branchStockRepository,
            UserRepository userRepository,
            AuditLogRepository auditLogRepository,
            PasswordEncoder passwordEncoder,
            PosSettlementHelper settlementHelper
    ) {
        this.orderRepository = orderRepository;
        this.shiftRepository = shiftRepository;
        this.branchRepository = branchRepository;
        this.diningTableRepository = diningTableRepository;
        this.productRepository = productRepository;
        this.branchStockRepository = branchStockRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.settlementHelper = settlementHelper;
    }

    public record CreateOrderItemCommand(
            UUID productId,
            int qty,
            List<UUID> modifierIds,
            String notes
    ) {
    }

    public record CreateOrderCommand(
            OrderType orderType,
            UUID tableId,
            int discountPercent,
            String supervisorPin,
            PaymentMethod paymentMethod,
            Long amountTendered,
            List<CreateOrderItemCommand> items
    ) {
    }

    public record QrisInitiationResult(
            Order order,
            UUID idempotencyKey,
            String qrContent
    ) {
    }

    @Transactional(readOnly = true)
    public List<Order> listOrders(UUID branchId, OrderStatus status) {
        return orderRepository.findByBranchIdAndStatusOrdered(branchId, status);
    }

    @Transactional(readOnly = true)
    public Order getOrder(UUID branchId, UUID orderId) {
        return orderRepository.findByIdAndBranchIdWithItems(orderId, branchId)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found"));
    }

    @Transactional(readOnly = true)
    public List<CrossSellSuggestion> getCrossSell(UUID branchId, List<UUID> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return List.of();
        }
        return orderRepository.findCrossSellSuggestions(branchId, productIds, 2);
    }

    @Transactional
    public Order createOrder(UUID branchId, UUID actorUserId, CreateOrderCommand cmd) {
        if (cmd.items() == null || cmd.items().isEmpty()) {
            throw new BusinessRuleException("EMPTY_ORDER_ITEMS", "Order must contain at least one item");
        }

        Shift activeShift = shiftRepository.findOpenByBranchId(branchId)
                .orElseThrow(() -> new BusinessRuleException(
                        "NO_OPEN_SHIFT",
                        "No active open shift for this branch. Please open a shift first."
                ));

        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found"));

        DiningTable selectedTable = validateTableForOrder(branchId, cmd.orderType(), cmd.tableId());

        UUID discountApproverId = null;
        boolean approvedByPin = false;
        if (PricingCalculator.requiresSupervisorPin(cmd.discountPercent())) {
            discountApproverId = verifySupervisorPin(cmd.supervisorPin());
            approvedByPin = true;
        }

        List<OrderItem> orderItems = new ArrayList<>();
        List<LineItemInput> pricingLines = new ArrayList<>();
        Map<UUID, Integer> requestedQtyByProduct = new HashMap<>();

        for (CreateOrderItemCommand itemCmd : cmd.items()) {
            if (itemCmd.qty() <= 0) {
                throw new BusinessRuleException("INVALID_QTY", "Item quantity must be at least 1");
            }
            Product product = productRepository.findByIdWithModifiers(itemCmd.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("PRODUCT_NOT_FOUND", "Menu item not found"));
            if (!product.active()) {
                throw new BusinessRuleException("PRODUCT_INACTIVE", product.name() + " is currently inactive");
            }

            requestedQtyByProduct.merge(product.id(), itemCmd.qty(), Integer::sum);

            List<OrderItemModifier> itemModifiers = resolveModifiers(product, itemCmd.modifierIds());
            long modifiersTotal = itemModifiers.stream()
                    .mapToLong(OrderItemModifier::priceDeltaSnapshot)
                    .sum();

            LineItemInput lineInput = new LineItemInput(product.sellingPrice(), modifiersTotal, itemCmd.qty());
            pricingLines.add(lineInput);

            orderItems.add(new OrderItem(
                    null,
                    null,
                    product.id(),
                    product.name(),
                    itemCmd.qty(),
                    product.sellingPrice(),
                    product.costPrice(),
                    modifiersTotal,
                    lineInput.lineTotal(),
                    itemCmd.notes(),
                    itemModifiers
            ));
        }

        // out-of-stock guardrail across aggregated quantities in the cart
        Map<UUID, Integer> stockMap = branchStockRepository.findStockQtyByBranchIdAndProductIds(
                branchId,
                new ArrayList<>(requestedQtyByProduct.keySet())
        );
        for (Map.Entry<UUID, Integer> entry : requestedQtyByProduct.entrySet()) {
            int available = stockMap.getOrDefault(entry.getKey(), 0);
            if (available <= 0) {
                throw new BusinessRuleException("OUT_OF_STOCK", "One or more selected menu items are out of stock");
            }
            if (available < entry.getValue()) {
                throw new BusinessRuleException("INSUFFICIENT_STOCK", "Requested quantity exceeds available stock");
            }
        }

        PricingBreakdown pricing = PricingCalculator.calculate(
                new PricingInput(cmd.orderType(), cmd.discountPercent(), pricingLines)
        );

        String orderNumber = generateOrderNumber(branch.code());
        OrderStatus initialStatus = cmd.paymentMethod() == PaymentMethod.QRIS
                ? OrderStatus.PENDING_PAYMENT
                : OrderStatus.OPEN_BILL;

        Instant now = Instant.now();
        Order draftOrder = new Order(
                null,
                branchId,
                activeShift.id(),
                actorUserId,
                selectedTable != null ? selectedTable.id() : null,
                orderNumber,
                cmd.orderType(),
                initialStatus,
                cmd.paymentMethod(),
                pricing.subtotal(),
                pricing.discountPercent(),
                pricing.discountAmount(),
                pricing.netSubtotal(),
                pricing.serviceCharge(),
                pricing.taxAmount(),
                pricing.grandTotal(),
                null,
                null,
                discountApproverId,
                null,
                null,
                null,
                approvedByPin,
                now,
                now,
                null,
                null,
                null,
                orderItems
        );

        Order saved = orderRepository.save(draftOrder);

        if (approvedByPin) {
            auditLogRepository.save(new AuditLog(
                    null,
                    branchId,
                    AuditEventType.LARGE_DISCOUNT,
                    actorUserId,
                    discountApproverId,
                    saved.orderNumber(),
                    "Manual discount " + pricing.discountPercent() + "% approved by Supervisor PIN",
                    "{\"discountPercent\":0}",
                    "{\"discountPercent\":" + pricing.discountPercent() + ",\"discountAmount\":" + pricing.discountAmount() + "}",
                    now
            ));
        }

        if (cmd.paymentMethod() == PaymentMethod.CASH) {
            long tendered = cmd.amountTendered() == null ? -1L : cmd.amountTendered();
            if (tendered < saved.grandTotal()) {
                throw new BusinessRuleException(
                        "INSUFFICIENT_PAYMENT",
                        "Amount tendered must be at least grand total (" + saved.grandTotal() + ")"
                );
            }
            long change = tendered - saved.grandTotal();
            return settlementHelper.settleOrderAsPaid(saved, PaymentMethod.CASH, tendered, change, actorUserId);
        }

        // hold bill or pending QRIS occupies dine-in table without deducting stock
        if (selectedTable != null) {
            occupyTable(selectedTable, saved.id());
        }

        return saved;
    }

    @Transactional
    public Order checkoutCash(UUID branchId, UUID actorUserId, UUID orderId, long amountTendered) {
        Order order = getOrder(branchId, orderId);
        if (order.status() != OrderStatus.OPEN_BILL && order.status() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessRuleException(
                    "INVALID_ORDER_STATE",
                    "Only OPEN_BILL or PENDING_PAYMENT orders can be paid"
            );
        }
        shiftRepository.findOpenByBranchId(branchId)
                .orElseThrow(() -> new BusinessRuleException(
                        "NO_OPEN_SHIFT",
                        "No active open shift for this branch. Please open a shift first."
                ));

        if (amountTendered < order.grandTotal()) {
            throw new BusinessRuleException(
                    "INSUFFICIENT_PAYMENT",
                    "Amount tendered must be at least grand total (" + order.grandTotal() + ")"
            );
        }
        long change = amountTendered - order.grandTotal();
        return settlementHelper.settleOrderAsPaid(order, PaymentMethod.CASH, amountTendered, change, actorUserId);
    }

    @Transactional
    public QrisInitiationResult initiateQris(UUID branchId, UUID orderId) {
        Order order = getOrder(branchId, orderId);
        if (order.status() != OrderStatus.OPEN_BILL && order.status() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessRuleException(
                    "INVALID_ORDER_STATE",
                    "Only OPEN_BILL or PENDING_PAYMENT orders can initiate QRIS"
            );
        }
        shiftRepository.findOpenByBranchId(branchId)
                .orElseThrow(() -> new BusinessRuleException(
                        "NO_OPEN_SHIFT",
                        "No active open shift for this branch. Please open a shift first."
                ));

        Instant now = Instant.now();
        Order updated = orderRepository.save(new Order(
                order.id(),
                order.branchId(),
                order.shiftId(),
                order.cashierId(),
                order.tableId(),
                order.orderNumber(),
                order.orderType(),
                OrderStatus.PENDING_PAYMENT,
                PaymentMethod.QRIS,
                order.subtotal(),
                order.discountPercent(),
                order.discountAmount(),
                order.netSubtotal(),
                order.serviceCharge(),
                order.taxAmount(),
                order.grandTotal(),
                null,
                null,
                order.discountApprovedBy(),
                order.voidReason(),
                order.voidedBy(),
                order.voidApprovedBy(),
                order.approvedByPin(),
                order.createdAt(),
                now,
                order.paidAt(),
                order.voidedAt(),
                order.cancelledAt(),
                order.items()
        ));

        UUID idempotencyKey = UUID.randomUUID();
        String qrContent = "000201010212KOPINUSA.ID.QRIS." + updated.orderNumber() + "." + updated.grandTotal();
        return new QrisInitiationResult(updated, idempotencyKey, qrContent);
    }

    @Transactional
    public Order moveTable(UUID branchId, UUID orderId, UUID targetTableId) {
        Order order = getOrder(branchId, orderId);
        if (order.orderType() != OrderType.DINE_IN || order.status() != OrderStatus.OPEN_BILL) {
            throw new BusinessRuleException(
                    "MOVE_TABLE_NOT_ALLOWED",
                    "Only DINE_IN OPEN_BILL orders can move tables"
            );
        }
        if (targetTableId.equals(order.tableId())) {
            return order;
        }

        DiningTable targetTable = diningTableRepository.findByIdAndBranchId(targetTableId, branchId)
                .orElseThrow(() -> new ResourceNotFoundException("TABLE_NOT_FOUND", "Target table not found"));
        if (!targetTable.active() || targetTable.status() != TableStatus.AVAILABLE || targetTable.activeOrderId() != null) {
            throw new BusinessRuleException("TABLE_NOT_AVAILABLE", "Target table is not available");
        }

        if (order.tableId() != null) {
            settlementHelper.releaseTable(order.tableId());
        }
        occupyTable(targetTable, order.id());

        Instant now = Instant.now();
        return orderRepository.save(new Order(
                order.id(),
                order.branchId(),
                order.shiftId(),
                order.cashierId(),
                targetTable.id(),
                order.orderNumber(),
                order.orderType(),
                order.status(),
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
                order.voidReason(),
                order.voidedBy(),
                order.voidApprovedBy(),
                order.approvedByPin(),
                order.createdAt(),
                now,
                order.paidAt(),
                order.voidedAt(),
                order.cancelledAt(),
                order.items()
        ));
    }

    @Transactional
    public Order cancelOrder(UUID branchId, UUID orderId) {
        Order order = getOrder(branchId, orderId);
        if (order.status() != OrderStatus.OPEN_BILL && order.status() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessRuleException(
                    "INVALID_ORDER_STATE",
                    "Only OPEN_BILL or PENDING_PAYMENT orders can be cancelled"
            );
        }

        if (order.tableId() != null) {
            settlementHelper.releaseTable(order.tableId());
        }

        Instant now = Instant.now();
        return orderRepository.save(new Order(
                order.id(),
                order.branchId(),
                order.shiftId(),
                order.cashierId(),
                order.tableId(),
                order.orderNumber(),
                order.orderType(),
                OrderStatus.CANCELLED,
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
                order.voidReason(),
                order.voidedBy(),
                order.voidApprovedBy(),
                order.approvedByPin(),
                order.createdAt(),
                now,
                order.paidAt(),
                order.voidedAt(),
                now,
                order.items()
        ));
    }

    private DiningTable validateTableForOrder(UUID branchId, OrderType orderType, UUID tableId) {
        if (orderType == OrderType.TAKE_AWAY) {
            if (tableId != null) {
                throw new BusinessRuleException("INVALID_TABLE_FOR_TAKE_AWAY", "Take away orders cannot assign a table");
            }
            return null;
        }
        if (tableId == null) {
            throw new BusinessRuleException("TABLE_REQUIRED", "Dine-in orders require a table");
        }
        DiningTable table = diningTableRepository.findByIdAndBranchId(tableId, branchId)
                .orElseThrow(() -> new ResourceNotFoundException("TABLE_NOT_FOUND", "Table not found in this branch"));
        if (!table.active() || table.status() != TableStatus.AVAILABLE || table.activeOrderId() != null) {
            throw new BusinessRuleException("TABLE_NOT_AVAILABLE", "Selected table is currently occupied or inactive");
        }
        return table;
    }

    private void occupyTable(DiningTable table, UUID orderId) {
        diningTableRepository.save(new DiningTable(
                table.id(),
                table.branchId(),
                table.code(),
                table.name(),
                table.capacity(),
                TableStatus.OCCUPIED,
                orderId,
                table.active(),
                table.createdAt(),
                table.updatedAt()
        ));
    }

    private UUID verifySupervisorPin(String rawPin) {
        if (rawPin == null || rawPin.isBlank()) {
            throw new BusinessRuleException(
                    "SUPERVISOR_PIN_REQUIRED",
                    "Supervisor PIN is required for discounts above 15%"
            );
        }
        User owner = userRepository.findFirstByRoleAndActiveTrue(UserRole.OWNER)
                .orElseThrow(() -> new ForbiddenException("SUPERVISOR_NOT_FOUND", "No active supervisor found"));
        if (owner.supervisorPinHash() == null || !passwordEncoder.matches(rawPin.trim(), owner.supervisorPinHash())) {
            throw new ForbiddenException("INVALID_SUPERVISOR_PIN", "Invalid Supervisor PIN");
        }
        return owner.id();
    }

    private List<OrderItemModifier> resolveModifiers(Product product, List<UUID> requestedModifierIds) {
        if (requestedModifierIds == null || requestedModifierIds.isEmpty()) {
            return List.of();
        }
        Map<UUID, ModifierGroup> groupByModId = new HashMap<>();
        Map<UUID, ProductModifier> modById = new HashMap<>();
        if (product.modifierGroups() != null) {
            for (ModifierGroup group : product.modifierGroups()) {
                if (group.modifiers() != null) {
                    for (ProductModifier mod : group.modifiers()) {
                        if (mod.active()) {
                            groupByModId.put(mod.id(), group);
                            modById.put(mod.id(), mod);
                        }
                    }
                }
            }
        }

        List<OrderItemModifier> resolved = new ArrayList<>();
        for (UUID modId : requestedModifierIds) {
            ProductModifier mod = modById.get(modId);
            ModifierGroup group = groupByModId.get(modId);
            if (mod == null || group == null) {
                throw new BusinessRuleException(
                        "INVALID_MODIFIER",
                        "Modifier does not belong to " + product.name()
                );
            }
            resolved.add(new OrderItemModifier(
                    null,
                    null,
                    mod.id(),
                    group.name(),
                    mod.name(),
                    mod.priceDelta()
            ));
        }
        return resolved;
    }

    private String generateOrderNumber(String branchCode) {
        String dateWib = LocalDate.now(WIB_ZONE).format(ORDER_DATE_FMT);
        String prefix = "KN-" + branchCode.toUpperCase() + "-" + dateWib + "-";
        long seq = orderRepository.countByOrderNumberPrefix(prefix) + 1;
        String suffix = String.format("%04d", seq);
        return prefix + suffix;
    }
}
