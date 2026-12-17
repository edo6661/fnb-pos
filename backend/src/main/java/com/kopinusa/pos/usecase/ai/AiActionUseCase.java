package com.kopinusa.pos.usecase.ai;

import com.kopinusa.pos.delivery.http.dto.response.AiActionResponse;
import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.domain.exception.ResourceNotFoundException;
import com.kopinusa.pos.domain.model.AuditLog;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.repository.AuditLogRepository;
import com.kopinusa.pos.domain.repository.ProductRepository;
import com.kopinusa.pos.usecase.inventory.InventoryUseCase;
import com.kopinusa.pos.usecase.inventory.InventoryUseCase.EnrichedStockMutation;
import com.kopinusa.pos.usecase.security.BranchGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AiActionUseCase {

    private final InventoryUseCase inventoryUseCase;
    private final ProductRepository productRepository;
    private final AuditLogRepository auditLogRepository;
    private final BranchGuard branchGuard;
    private final ObjectMapper objectMapper;
    private final Set<String> appliedActionKeys = ConcurrentHashMap.newKeySet();

    public AiActionUseCase(
            InventoryUseCase inventoryUseCase,
            ProductRepository productRepository,
            AuditLogRepository auditLogRepository,
            BranchGuard branchGuard,
            ObjectMapper objectMapper
    ) {
        this.inventoryUseCase = inventoryUseCase;
        this.productRepository = productRepository;
        this.auditLogRepository = auditLogRepository;
        this.branchGuard = branchGuard;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AiActionResponse draftRestock(
            UUID ownerUserId,
            UserRole role,
            UUID assignedBranchId,
            String branchHeader,
            String actionKey,
            UUID bodyBranchId,
            UUID productId,
            int qty,
            String notes
    ) {
        String key = actionKey.trim();
        if (isAlreadyApplied(key)) {
            return new AiActionResponse(key, "DRAFT_RESTOCK", true, "Action already applied", key);
        }

        String targetBranchStr = bodyBranchId != null ? bodyBranchId.toString() : branchHeader;
        UUID branchId = branchGuard.requireOperationalBranch(role, assignedBranchId, targetBranchStr);

        String effectiveNotes = (notes != null && !notes.isBlank() ? notes.trim() : "AI Copilot Restock")
                + " [actionKey:" + key + "]";

        EnrichedStockMutation mutation = inventoryUseCase.restock(
                branchId,
                ownerUserId,
                productId,
                qty,
                effectiveNotes
        );

        auditLogRepository.save(new AuditLog(
                null,
                branchId,
                AuditEventType.STOCK_OPNAME,
                ownerUserId,
                ownerUserId,
                safeReferenceId(mutation.mutation().referenceId()),
                effectiveNotes,
                toJson(Map.of("stockBefore", mutation.mutation().stockBefore())),
                toJson(Map.of(
                        "stockAfter", mutation.mutation().stockAfter(),
                        "qtyAdded", qty,
                        "actionKey", key
                )),
                null
        ));

        appliedActionKeys.add(key);
        return new AiActionResponse(
                key,
                "DRAFT_RESTOCK",
                false,
                "Restock applied successfully",
                mutation.mutation().referenceId()
        );
    }

    @Transactional
    public AiActionResponse promoDiscount(
            UUID ownerUserId,
            String actionKey,
            UUID productId,
            int discountPercent,
            String reason
    ) {
        String key = actionKey.trim();
        if (isAlreadyApplied(key)) {
            return new AiActionResponse(key, "PROMO_DISCOUNT", true, "Action already applied", key);
        }

        Product product = productRepository.findByIdWithModifiers(productId)
                .orElseThrow(() -> new ResourceNotFoundException("PRODUCT_NOT_FOUND", "Product not found"));

        int oldDiscount = product.promoDiscountPercent();
        Product updated = new Product(
                product.id(),
                product.categoryId(),
                product.sku(),
                product.slug(),
                product.name(),
                product.description(),
                product.sellingPrice(),
                product.costPrice(),
                product.lowStockThreshold(),
                product.imagePath(),
                discountPercent,
                product.active(),
                product.createdAt(),
                product.updatedAt(),
                product.modifierGroups()
        );
        productRepository.save(updated);

        String effectiveReason = (reason != null && !reason.isBlank() ? reason.trim() : "AI Copilot Promo")
                + " [actionKey:" + key + "]";

        auditLogRepository.save(new AuditLog(
                null,
                null,
                AuditEventType.PROMO_APPLIED,
                ownerUserId,
                ownerUserId,
                safeReferenceId(productId.toString()),
                effectiveReason,
                toJson(Map.of("promoDiscountPercent", oldDiscount)),
                toJson(Map.of("promoDiscountPercent", discountPercent, "actionKey", key)),
                null
        ));

        appliedActionKeys.add(key);
        return new AiActionResponse(
                key,
                "PROMO_DISCOUNT",
                false,
                "Promo discount applied successfully",
                productId.toString()
        );
    }

    private boolean isAlreadyApplied(String actionKey) {
        if (appliedActionKeys.contains(actionKey)) {
            return true;
        }
        String marker = "[actionKey:" + actionKey + "]";
        boolean existsInAudit = auditLogRepository.findFiltered(null, null, null, null).stream()
                .anyMatch(a -> a.reason() != null && a.reason().contains(marker));
        if (existsInAudit) {
            appliedActionKeys.add(actionKey);
            return true;
        }
        return false;
    }

    // audit_logs.reference_id is VARCHAR(64); truncate long keys safely while keeping full actionKey in reason/afterState
    private String safeReferenceId(String referenceId) {
        if (referenceId == null) {
            return null;
        }
        return referenceId.length() <= 64 ? referenceId : referenceId.substring(0, 64);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
