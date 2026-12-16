package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.model.CrossSellSuggestion;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.domain.model.OrderItem;
import com.kopinusa.pos.domain.model.OrderItemModifier;
import com.kopinusa.pos.domain.repository.OrderRepository;
import com.kopinusa.pos.repository.jpa.OrderJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.OrderEntity;
import com.kopinusa.pos.repository.jpa.entity.OrderItemEntity;
import com.kopinusa.pos.repository.jpa.entity.OrderItemModifierEntity;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaOrderRepositoryAdapter implements OrderRepository {

    private final OrderJpaRepository jpaRepository;

    public JpaOrderRepositoryAdapter(OrderJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Order save(Order order) {
        OrderEntity entity = order.id() != null
                ? jpaRepository.findByIdWithItems(order.id()).orElseGet(OrderEntity::new)
                : new OrderEntity();

        entity.setBranchId(order.branchId());
        entity.setShiftId(order.shiftId());
        entity.setCashierId(order.cashierId());
        entity.setTableId(order.tableId());
        entity.setOrderNumber(order.orderNumber());
        entity.setOrderType(order.orderType());
        entity.setStatus(order.status());
        entity.setPaymentMethod(order.paymentMethod());
        entity.setSubtotal(order.subtotal());
        entity.setDiscountPercent(order.discountPercent());
        entity.setDiscountAmount(order.discountAmount());
        entity.setNetSubtotal(order.netSubtotal());
        entity.setServiceCharge(order.serviceCharge());
        entity.setTaxAmount(order.taxAmount());
        entity.setGrandTotal(order.grandTotal());
        entity.setAmountTendered(order.amountTendered());
        entity.setChangeAmount(order.changeAmount());
        entity.setDiscountApprovedBy(order.discountApprovedBy());
        entity.setVoidReason(order.voidReason());
        entity.setVoidedBy(order.voidedBy());
        entity.setVoidApprovedBy(order.voidApprovedBy());
        entity.setApprovedByPin(order.approvedByPin());
        entity.setPaidAt(order.paidAt());
        entity.setVoidedAt(order.voidedAt());
        entity.setCancelledAt(order.cancelledAt());

        if (order.items() != null && entity.getItems().isEmpty()) {
            for (OrderItem item : order.items()) {
                OrderItemEntity itemEntity = new OrderItemEntity();
                itemEntity.setOrder(entity);
                itemEntity.setProductId(item.productId());
                itemEntity.setProductNameSnapshot(item.productNameSnapshot());
                itemEntity.setQty(item.qty());
                itemEntity.setUnitSellingPrice(item.unitSellingPrice());
                itemEntity.setUnitCostPrice(item.unitCostPrice());
                itemEntity.setModifiersTotal(item.modifiersTotal());
                itemEntity.setLineTotal(item.lineTotal());
                itemEntity.setNotes(item.notes());

                if (item.modifiers() != null) {
                    for (OrderItemModifier mod : item.modifiers()) {
                        OrderItemModifierEntity modEntity = new OrderItemModifierEntity();
                        modEntity.setOrderItem(itemEntity);
                        modEntity.setModifierId(mod.modifierId());
                        modEntity.setGroupNameSnapshot(mod.groupNameSnapshot());
                        modEntity.setModifierNameSnapshot(mod.modifierNameSnapshot());
                        modEntity.setPriceDeltaSnapshot(mod.priceDeltaSnapshot());
                        itemEntity.getModifiers().add(modEntity);
                    }
                }
                entity.getItems().add(itemEntity);
            }
        }

        OrderEntity saved = jpaRepository.save(entity);
        return toDomain(saved);
    }

    @Override
    public Optional<Order> findByIdWithItems(UUID id) {
        return jpaRepository.findByIdWithItems(id).map(this::toDomain);
    }

    @Override
    public Optional<Order> findByIdAndBranchIdWithItems(UUID id, UUID branchId) {
        return jpaRepository.findByIdAndBranchIdWithItems(id, branchId).map(this::toDomain);
    }

    @Override
    public List<Order> findByBranchIdAndStatusOrdered(UUID branchId, OrderStatus status) {
        return jpaRepository.findByBranchIdAndStatusOrdered(branchId, status).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public long countByOrderNumberPrefix(String prefix) {
        return jpaRepository.countByOrderNumberStartingWith(prefix);
    }

    @Override
    public List<CrossSellSuggestion> findCrossSellSuggestions(UUID branchId, List<UUID> productIds, int limit) {
        if (productIds == null || productIds.isEmpty()) {
            return List.of();
        }
        return jpaRepository.findCrossSellSuggestions(branchId, productIds, limit).stream()
                .map(p -> new CrossSellSuggestion(
                        p.getProductId(),
                        p.getSku(),
                        p.getName(),
                        p.getSellingPrice(),
                        p.getImagePath(),
                        p.getStockQty(),
                        p.getCoOccurrenceCount()
                ))
                .toList();
    }

    private Order toDomain(OrderEntity e) {
        List<OrderItem> items = e.getItems().stream()
                .map(i -> new OrderItem(
                        i.getId(),
                        e.getId(),
                        i.getProductId(),
                        i.getProductNameSnapshot(),
                        i.getQty(),
                        i.getUnitSellingPrice(),
                        i.getUnitCostPrice(),
                        i.getModifiersTotal(),
                        i.getLineTotal(),
                        i.getNotes(),
                        i.getModifiers().stream()
                                .map(m -> new OrderItemModifier(
                                        m.getId(),
                                        i.getId(),
                                        m.getModifierId(),
                                        m.getGroupNameSnapshot(),
                                        m.getModifierNameSnapshot(),
                                        m.getPriceDeltaSnapshot()
                                ))
                                .toList()
                ))
                .toList();

        return new Order(
                e.getId(),
                e.getBranchId(),
                e.getShiftId(),
                e.getCashierId(),
                e.getTableId(),
                e.getOrderNumber(),
                e.getOrderType(),
                e.getStatus(),
                e.getPaymentMethod(),
                e.getSubtotal(),
                e.getDiscountPercent(),
                e.getDiscountAmount(),
                e.getNetSubtotal(),
                e.getServiceCharge(),
                e.getTaxAmount(),
                e.getGrandTotal(),
                e.getAmountTendered(),
                e.getChangeAmount(),
                e.getDiscountApprovedBy(),
                e.getVoidReason(),
                e.getVoidedBy(),
                e.getVoidApprovedBy(),
                e.isApprovedByPin(),
                e.getCreatedAt(),
                e.getUpdatedAt(),
                e.getPaidAt(),
                e.getVoidedAt(),
                e.getCancelledAt(),
                items
        );
    }
}
