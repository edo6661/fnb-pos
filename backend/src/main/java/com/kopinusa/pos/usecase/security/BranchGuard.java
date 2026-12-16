package com.kopinusa.pos.usecase.security;

import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.domain.exception.BusinessRuleException;
import com.kopinusa.pos.domain.exception.ForbiddenException;
import com.kopinusa.pos.domain.exception.ResourceNotFoundException;
import com.kopinusa.pos.domain.repository.BranchRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class BranchGuard {

    private final BranchRepository branchRepository;

    public BranchGuard(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    public record BranchContext(boolean allBranches, UUID branchId) {
        public static BranchContext all() {
            return new BranchContext(true, null);
        }

        public static BranchContext single(UUID branchId) {
            return new BranchContext(false, branchId);
        }
    }

    public BranchContext resolveMonitoringBranch(UserRole role, UUID assignedBranchId, String requestedBranch) {
        String normalized = requestedBranch == null ? "" : requestedBranch.trim();

        if (role == UserRole.CASHIER) {
            if (assignedBranchId == null) {
                throw new ForbiddenException("BRANCH_ACCESS_DENIED", "Cashier has no assigned branch");
            }
            if (!normalized.isEmpty()) {
                if ("ALL".equalsIgnoreCase(normalized)) {
                    throw new ForbiddenException("BRANCH_ACCESS_DENIED", "Cashier cannot access all branches");
                }
                UUID parsed = parseBranchUuid(normalized);
                if (!parsed.equals(assignedBranchId)) {
                    throw new ForbiddenException("BRANCH_ACCESS_DENIED", "Cashier cannot access another branch");
                }
            }
            return BranchContext.single(assignedBranchId);
        }

        // owner can view ALL branches on monitoring endpoints or scope to a specific active branch
        if (normalized.isEmpty() || "ALL".equalsIgnoreCase(normalized)) {
            return BranchContext.all();
        }

        UUID parsed = parseBranchUuid(normalized);
        branchRepository.findById(parsed)
                .orElseThrow(() -> new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found"));
        return BranchContext.single(parsed);
    }

    public UUID requireOperationalBranch(UserRole role, UUID assignedBranchId, String requestedBranch) {
        BranchContext context = resolveMonitoringBranch(role, assignedBranchId, requestedBranch);
        if (context.allBranches()) {
            throw new BusinessRuleException(
                    "BRANCH_SELECTION_REQUIRED",
                    "Please select a specific branch for operational actions"
            );
        }
        return context.branchId();
    }

    private UUID parseBranchUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException("INVALID_BRANCH_ID", "Invalid branch identifier");
        }
    }
}
