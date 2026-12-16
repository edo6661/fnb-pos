package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.request.CategoryRequest;
import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.CategoryResponse;
import com.kopinusa.pos.domain.model.Category;
import com.kopinusa.pos.usecase.master.CategoryUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private final CategoryUseCase categoryUseCase;

    public CategoryController(CategoryUseCase categoryUseCase) {
        this.categoryUseCase = categoryUseCase;
    }

    @GetMapping
    public ApiResponse<List<CategoryResponse>> listCategories(
            @RequestParam(defaultValue = "false") boolean activeOnly
    ) {
        List<CategoryResponse> items = categoryUseCase.listCategories(activeOnly)
                .stream()
                .map(CategoryResponse::from)
                .toList();
        return ApiResponse.ok("Categories retrieved", items);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<CategoryResponse> createCategory(@Valid @RequestBody CategoryRequest request) {
        Category created = categoryUseCase.createCategory(
                request.slug(),
                request.name(),
                request.sortOrder() == null ? 0 : request.sortOrder(),
                request.active() == null || request.active()
        );
        return ApiResponse.ok("Category created", CategoryResponse.from(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<CategoryResponse> updateCategory(
            @PathVariable UUID id,
            @Valid @RequestBody CategoryRequest request
    ) {
        Category updated = categoryUseCase.updateCategory(
                id,
                request.slug(),
                request.name(),
                request.sortOrder() == null ? 0 : request.sortOrder(),
                request.active() == null || request.active()
        );
        return ApiResponse.ok("Category updated", CategoryResponse.from(updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<Void> deleteCategory(@PathVariable UUID id) {
        categoryUseCase.deleteCategory(id);
        return ApiResponse.ok("Category archived", null);
    }
}
