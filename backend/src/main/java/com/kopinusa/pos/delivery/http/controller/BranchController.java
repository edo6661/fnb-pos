package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.BranchResponse;
import com.kopinusa.pos.delivery.http.middleware.security.AuthenticatedUser;
import com.kopinusa.pos.usecase.master.BranchUseCase;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/branches")
public class BranchController {

    private final BranchUseCase branchUseCase;

    public BranchController(BranchUseCase branchUseCase) {
        this.branchUseCase = branchUseCase;
    }

    @GetMapping
    public ApiResponse<List<BranchResponse>> listBranches(@AuthenticationPrincipal AuthenticatedUser principal) {
        List<BranchResponse> branches = branchUseCase
                .listAccessibleBranches(principal.role(), principal.assignedBranchId())
                .stream()
                .map(BranchResponse::from)
                .toList();
        return ApiResponse.ok("Branches retrieved", branches);
    }
}
