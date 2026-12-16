package com.kopinusa.pos.usecase.master;

import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.repository.BranchRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class BranchUseCase {

    private final BranchRepository branchRepository;

    public BranchUseCase(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    public List<Branch> listAccessibleBranches(UserRole role, UUID assignedBranchId) {
        if (role == UserRole.CASHIER) {
            if (assignedBranchId == null) {
                return List.of();
            }
            return branchRepository.findById(assignedBranchId)
                    .filter(Branch::active)
                    .map(List::of)
                    .orElse(List.of());
        }
        return branchRepository.findAllActive();
    }
}
