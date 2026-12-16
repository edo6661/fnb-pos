package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.enums.ModifierSelectionType;
import com.kopinusa.pos.domain.model.ModifierGroup;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.model.ProductModifier;

import java.util.List;
import java.util.UUID;

public record MenuResponse(
        UUID id,
        UUID categoryId,
        String sku,
        String slug,
        String name,
        String description,
        long sellingPrice,
        long costPrice,
        int lowStockThreshold,
        String imagePath,
        int promoDiscountPercent,
        int stockQty,
        boolean active,
        List<ModifierGroupResponse> modifierGroups
) {
    public record ModifierGroupResponse(
            UUID id,
            String name,
            ModifierSelectionType selectionType,
            boolean required,
            int sortOrder,
            List<ModifierOptionResponse> modifiers
    ) {
        public static ModifierGroupResponse from(ModifierGroup group) {
            return new ModifierGroupResponse(
                    group.id(),
                    group.name(),
                    group.selectionType(),
                    group.required(),
                    group.sortOrder(),
                    group.modifiers().stream().map(ModifierOptionResponse::from).toList()
            );
        }
    }

    public record ModifierOptionResponse(
            UUID id,
            String name,
            long priceDelta,
            boolean isDefault,
            boolean active,
            int sortOrder
    ) {
        public static ModifierOptionResponse from(ProductModifier mod) {
            return new ModifierOptionResponse(
                    mod.id(),
                    mod.name(),
                    mod.priceDelta(),
                    mod.isDefault(),
                    mod.active(),
                    mod.sortOrder()
            );
        }
    }

    public static MenuResponse from(Product product, int stockQty) {
        return new MenuResponse(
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
                product.promoDiscountPercent(),
                stockQty,
                product.active(),
                product.modifierGroups().stream().map(ModifierGroupResponse::from).toList()
        );
    }
}
