package com.kopinusa.pos.repository.jpa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "order_item_modifiers")
public class OrderItemModifierEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_item_id", nullable = false)
    private OrderItemEntity orderItem;

    @Column(name = "modifier_id")
    private UUID modifierId;

    @Column(name = "group_name_snapshot", nullable = false, length = 100)
    private String groupNameSnapshot;

    @Column(name = "modifier_name_snapshot", nullable = false, length = 100)
    private String modifierNameSnapshot;

    @Column(name = "price_delta_snapshot", nullable = false)
    private long priceDeltaSnapshot;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public OrderItemEntity getOrderItem() { return orderItem; }
    public void setOrderItem(OrderItemEntity orderItem) { this.orderItem = orderItem; }
    public UUID getModifierId() { return modifierId; }
    public void setModifierId(UUID modifierId) { this.modifierId = modifierId; }
    public String getGroupNameSnapshot() { return groupNameSnapshot; }
    public void setGroupNameSnapshot(String groupNameSnapshot) { this.groupNameSnapshot = groupNameSnapshot; }
    public String getModifierNameSnapshot() { return modifierNameSnapshot; }
    public void setModifierNameSnapshot(String modifierNameSnapshot) { this.modifierNameSnapshot = modifierNameSnapshot; }
    public long getPriceDeltaSnapshot() { return priceDeltaSnapshot; }
    public void setPriceDeltaSnapshot(long priceDeltaSnapshot) { this.priceDeltaSnapshot = priceDeltaSnapshot; }
}
