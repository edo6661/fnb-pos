package com.kopinusa.pos.usecase.master;

import com.kopinusa.pos.domain.exception.ConflictException;
import com.kopinusa.pos.domain.exception.ResourceNotFoundException;
import com.kopinusa.pos.domain.model.Category;
import com.kopinusa.pos.domain.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CategoryUseCase {

    private final CategoryRepository categoryRepository;

    public CategoryUseCase(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public List<Category> listCategories(boolean activeOnly) {
        return categoryRepository.findAllOrdered(activeOnly);
    }

    @Transactional
    public Category createCategory(String slug, String name, int sortOrder, boolean active) {
        String normalizedSlug = slug.trim().toLowerCase();
        if (categoryRepository.existsBySlug(normalizedSlug)) {
            throw new ConflictException("CATEGORY_SLUG_EXISTS", "Category slug already exists");
        }
        Category category = new Category(null, normalizedSlug, name.trim(), sortOrder, active, null, null);
        return categoryRepository.save(category);
    }

    @Transactional
    public Category updateCategory(UUID id, String slug, String name, int sortOrder, boolean active) {
        Category existing = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("CATEGORY_NOT_FOUND", "Category not found"));

        String normalizedSlug = slug.trim().toLowerCase();
        if (categoryRepository.existsBySlugAndIdNot(normalizedSlug, id)) {
            throw new ConflictException("CATEGORY_SLUG_EXISTS", "Category slug already exists");
        }

        Category updated = new Category(
                existing.id(),
                normalizedSlug,
                name.trim(),
                sortOrder,
                active,
                existing.createdAt(),
                existing.updatedAt()
        );
        return categoryRepository.save(updated);
    }

    @Transactional
    public void deleteCategory(UUID id) {
        Category existing = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("CATEGORY_NOT_FOUND", "Category not found"));

        // soft-archive preserves historical product/category integrity
        Category archived = new Category(
                existing.id(),
                existing.slug(),
                existing.name(),
                existing.sortOrder(),
                false,
                existing.createdAt(),
                existing.updatedAt()
        );
        categoryRepository.save(archived);
    }
}
