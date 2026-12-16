package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.model.Category;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository {
    List<Category> findAllOrdered(boolean activeOnly);
    Optional<Category> findById(UUID id);
    Optional<Category> findBySlug(String slug);
    boolean existsBySlug(String slug);
    boolean existsBySlugAndIdNot(String slug, UUID id);
    Category save(Category category);
    void deleteById(UUID id);
    long count();
}
