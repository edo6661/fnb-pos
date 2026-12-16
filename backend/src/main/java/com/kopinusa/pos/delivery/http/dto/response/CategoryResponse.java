package com.kopinusa.pos.delivery.http.dto.response;

import com.kopinusa.pos.domain.model.Category;

import java.util.UUID;

public record CategoryResponse(
        UUID id,
        String slug,
        String name,
        int sortOrder,
        boolean active
) {
    public static CategoryResponse from(Category category) {
        return new CategoryResponse(
                category.id(),
                category.slug(),
                category.name(),
                category.sortOrder(),
                category.active()
        );
    }
}
