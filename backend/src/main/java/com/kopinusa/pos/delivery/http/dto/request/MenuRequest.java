package com.kopinusa.pos.delivery.http.dto.request;

import com.kopinusa.pos.domain.enums.ModifierSelectionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record MenuRequest(
        @NotNull(message = "Category ID is required")
        UUID categoryId,

        @NotBlank(message = "SKU is required")
        @Size(max = 64, message = "SKU must be at most 64 characters")
        String sku,

        @NotBlank(message = "Slug is required")
        @Size(max = 120, message = "Slug must be at most 120 characters")
        String slug,

        @NotBlank(message = "Name is required")
        @Size(max = 150, message = "Name must be at most 150 characters")
        String name,

        String description,

        @Min(value = 0, message = "Selling price must be >= 0")
        long sellingPrice,

        @Min(value = 0, message = "Cost price must be >= 0")
        long costPrice,

        @Min(value = 0, message = "Low stock threshold must be >= 0")
        Integer lowStockThreshold,

        @Size(max = 255, message = "Image path must be at most 255 characters")
        String imagePath,

        @Min(value = 0, message = "Promo discount must be >= 0")
        @Max(value = 100, message = "Promo discount must be <= 100")
        Integer promoDiscountPercent,

        Boolean active,

        @Valid
        List<ModifierGroupRequest> modifierGroups
) {
    public record ModifierGroupRequest(
            @NotBlank(message = "Modifier group name is required")
            @Size(max = 100)
            String name,

            @NotNull(message = "Selection type is required")
            ModifierSelectionType selectionType,

            Boolean required,
            Integer sortOrder,

            @Valid
            List<ModifierOptionRequest> modifiers
    ) {
    }

    public record ModifierOptionRequest(
            @NotBlank(message = "Modifier name is required")
            @Size(max = 100)
            String name,

            long priceDelta,
            Boolean isDefault,
            Boolean active,
            Integer sortOrder
    ) {
    }
}
