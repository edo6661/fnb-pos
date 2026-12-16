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
@Table(name = "product_modifiers")
public class ProductModifierEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "modifier_group_id", nullable = false)
    private ModifierGroupEntity modifierGroup;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "price_delta", nullable = false)
    private long priceDelta = 0L;

    @Column(name = "is_default", nullable = false)
    private boolean isDefault = false;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder = 0;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public ModifierGroupEntity getModifierGroup() { return modifierGroup; }
    public void setModifierGroup(ModifierGroupEntity modifierGroup) { this.modifierGroup = modifierGroup; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public long getPriceDelta() { return priceDelta; }
    public void setPriceDelta(long priceDelta) { this.priceDelta = priceDelta; }
    public boolean isDefault() { return isDefault; }
    public void setDefault(boolean aDefault) { isDefault = aDefault; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
}
