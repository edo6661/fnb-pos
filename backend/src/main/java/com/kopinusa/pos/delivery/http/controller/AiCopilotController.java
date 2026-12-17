package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.request.AiChatRequest;
import com.kopinusa.pos.delivery.http.dto.request.AiDraftRestockRequest;
import com.kopinusa.pos.delivery.http.dto.request.AiPromoDiscountRequest;
import com.kopinusa.pos.delivery.http.dto.response.AiActionResponse;
import com.kopinusa.pos.delivery.http.dto.response.AiChatResponse;
import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.middleware.security.AuthenticatedUser;
import com.kopinusa.pos.usecase.ai.AiActionUseCase;
import com.kopinusa.pos.usecase.ai.AiCopilotUseCase;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ai")
public class AiCopilotController {

    private final AiCopilotUseCase aiCopilotUseCase;
    private final AiActionUseCase aiActionUseCase;

    public AiCopilotController(AiCopilotUseCase aiCopilotUseCase, AiActionUseCase aiActionUseCase) {
        this.aiCopilotUseCase = aiCopilotUseCase;
        this.aiActionUseCase = aiActionUseCase;
    }

    @PostMapping("/copilot/chat")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<AiChatResponse> chat(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestHeader(value = "Accept-Language", required = false) String acceptLanguage,
            @Valid @RequestBody AiChatRequest request
    ) {
        String lang = request.language() != null && !request.language().isBlank()
                ? request.language()
                : (acceptLanguage != null && acceptLanguage.toLowerCase().startsWith("en") ? "en" : "id");
        AiChatResponse response = aiCopilotUseCase.chat(
                principal.userId(),
                principal.role(),
                principal.assignedBranchId(),
                branchHeader,
                request.prompt(),
                lang,
                request.history()
        );
        return ApiResponse.ok("AI Copilot response generated", response);
    }

    @PostMapping("/actions/draft-restock")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<AiActionResponse> draftRestock(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @Valid @RequestBody AiDraftRestockRequest request
    ) {
        AiActionResponse response = aiActionUseCase.draftRestock(
                principal.userId(),
                principal.role(),
                principal.assignedBranchId(),
                branchHeader,
                request.actionKey(),
                request.branchId(),
                request.productId(),
                request.qty(),
                request.notes()
        );
        return ApiResponse.ok(response.message(), response);
    }

    @PostMapping("/actions/promo-discount")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<AiActionResponse> promoDiscount(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody AiPromoDiscountRequest request
    ) {
        AiActionResponse response = aiActionUseCase.promoDiscount(
                principal.userId(),
                request.actionKey(),
                request.productId(),
                request.discountPercent(),
                request.reason()
        );
        return ApiResponse.ok(response.message(), response);
    }
}
