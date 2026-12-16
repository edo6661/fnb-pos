package com.kopinusa.pos.repository.jpa.entity;

import com.kopinusa.pos.domain.enums.ShiftStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "shifts")
public class ShiftEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "cashier_id", nullable = false)
    private UUID cashierId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ShiftStatus status = ShiftStatus.OPEN;

    @Column(name = "opening_cash", nullable = false)
    private long openingCash;

    @Column(name = "expected_cash", nullable = false)
    private long expectedCash;

    @Column(name = "actual_cash")
    private Long actualCash;

    @Column(name = "variance")
    private Long variance;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "opened_at", nullable = false, updatable = false)
    private Instant openedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @PrePersist
    void onCreate() {
        if (openedAt == null) openedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }
    public UUID getCashierId() { return cashierId; }
    public void setCashierId(UUID cashierId) { this.cashierId = cashierId; }
    public ShiftStatus getStatus() { return status; }
    public void setStatus(ShiftStatus status) { this.status = status; }
    public long getOpeningCash() { return openingCash; }
    public void setOpeningCash(long openingCash) { this.openingCash = openingCash; }
    public long getExpectedCash() { return expectedCash; }
    public void setExpectedCash(long expectedCash) { this.expectedCash = expectedCash; }
    public Long getActualCash() { return actualCash; }
    public void setActualCash(Long actualCash) { this.actualCash = actualCash; }
    public Long getVariance() { return variance; }
    public void setVariance(Long variance) { this.variance = variance; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getOpenedAt() { return openedAt; }
    public void setOpenedAt(Instant openedAt) { this.openedAt = openedAt; }
    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
}
