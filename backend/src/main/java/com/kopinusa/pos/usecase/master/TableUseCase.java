package com.kopinusa.pos.usecase.master;

import com.kopinusa.pos.domain.enums.TableStatus;
import com.kopinusa.pos.domain.exception.BusinessRuleException;
import com.kopinusa.pos.domain.exception.ConflictException;
import com.kopinusa.pos.domain.exception.ResourceNotFoundException;
import com.kopinusa.pos.domain.model.DiningTable;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.DiningTableRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TableUseCase {

    private final BranchRepository branchRepository;
    private final DiningTableRepository diningTableRepository;

    public TableUseCase(BranchRepository branchRepository, DiningTableRepository diningTableRepository) {
        this.branchRepository = branchRepository;
        this.diningTableRepository = diningTableRepository;
    }

    public List<DiningTable> listTables(UUID branchId, boolean activeOnly) {
        return diningTableRepository.findByBranchIdOrdered(branchId, activeOnly);
    }

    @Transactional
    public DiningTable createTable(UUID branchId, String code, String name, int capacity, boolean active) {
        String normalizedCode = code.trim().toUpperCase();
        if (diningTableRepository.existsByBranchIdAndCode(branchId, normalizedCode)) {
            throw new ConflictException("TABLE_CODE_EXISTS", "Table code already exists in this branch");
        }
        DiningTable table = new DiningTable(
                null,
                branchId,
                normalizedCode,
                name.trim(),
                capacity,
                TableStatus.AVAILABLE,
                null,
                active,
                null,
                null
        );
        return diningTableRepository.save(table);
    }

    @Transactional
    public DiningTable updateTable(UUID branchId, UUID tableId, String code, String name, int capacity, boolean active) {
        // the saved row carries the occupied status, so read it after any running checkout
        branchRepository.lockForUpdate(branchId);
        DiningTable existing = diningTableRepository.findById(tableId)
                .filter(t -> t.branchId().equals(branchId))
                .orElseThrow(() -> new ResourceNotFoundException("TABLE_NOT_FOUND", "Table not found in selected branch"));

        String normalizedCode = code.trim().toUpperCase();
        if (diningTableRepository.existsByBranchIdAndCodeAndIdNot(branchId, normalizedCode, tableId)) {
            throw new ConflictException("TABLE_CODE_EXISTS", "Table code already exists in this branch");
        }

        DiningTable updated = new DiningTable(
                existing.id(),
                existing.branchId(),
                normalizedCode,
                name.trim(),
                capacity,
                existing.status(),
                existing.activeOrderId(),
                active,
                existing.createdAt(),
                existing.updatedAt()
        );
        return diningTableRepository.save(updated);
    }

    @Transactional
    public void deleteTable(UUID branchId, UUID tableId) {
        // the saved row carries the occupied status, so read it after any running checkout
        branchRepository.lockForUpdate(branchId);
        DiningTable existing = diningTableRepository.findById(tableId)
                .filter(t -> t.branchId().equals(branchId))
                .orElseThrow(() -> new ResourceNotFoundException("TABLE_NOT_FOUND", "Table not found in selected branch"));

        if (existing.status() == TableStatus.OCCUPIED) {
            throw new BusinessRuleException("TABLE_OCCUPIED", "Cannot archive an occupied table");
        }

        DiningTable archived = new DiningTable(
                existing.id(),
                existing.branchId(),
                existing.code(),
                existing.name(),
                existing.capacity(),
                existing.status(),
                existing.activeOrderId(),
                false,
                existing.createdAt(),
                existing.updatedAt()
        );
        diningTableRepository.save(archived);
    }
}
