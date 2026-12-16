package com.kopinusa.pos.repository.jpa.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "order_items")
public class OrderItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private OrderEntity order;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "product_name_snapshot", nullable = false, length = 150)
    private String productNameSnapshot;

    @Column(nullable = false)
    private int qty;

    @Column(name = "unit_selling_price", nullable = false)
    private long unitSellingPrice;

    @Column(name = "unit_cost_price", nullable = false)
    private long unitCostPrice;

    @Column(name = "modifiers_total", nullable = false)
    private long modifiersTotal;

    @Column(name = "line_total", nullable = false)
    private long lineTotal;

    @Column(length = 255)
    private String notes;

    @OneToMany(mappedBy = "orderItem", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItemModifierEntity> modifiers = new ArrayList<>();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public OrderEntity getOrder() { return order; }
    public void setOrder(OrderEntity order) { this.order = order; }
    public UUID getProductId() { return productId; }
    public void setProductId(UUID productId) { this.productId = productId; }
    public String getProductNameSnapshot() { return productNameSnapshot; }
    public void setProductNameSnapshot(String productNameSnapshot) { this.productNameSnapshot = productNameSnapshot; }
    public int getQty() { return qty; }
    public void setQty(int qty) { this.qty = qty; }
    public long getUnitSellingPrice() { return unitSellingPrice; }
    public void setUnitSellingPrice(long unitSellingPrice) { this.unitSellingPrice = unitSellingPrice; }
    public long getUnitCostPrice() { return unitCostPrice; }
    public void setUnitCostPrice(long unitCostPrice) { this.unitCostPrice = unitCostPrice; }
    public long getModifiersTotal() { return modifiersTotal; }
    public void setModifiersTotal(long modifiersTotal) { this.modifiersTotal = modifiersTotal; }
    public long getLineTotal() { return lineTotal; }
    public void setLineTotal(long lineTotal) { this.lineTotal = lineTotal; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public List<OrderItemModifierEntity> getModifiers() { return modifiers; }
    public void setModifiers(List<OrderItemModifierEntity> modifiers) { this.modifiers = modifiers; }
}
