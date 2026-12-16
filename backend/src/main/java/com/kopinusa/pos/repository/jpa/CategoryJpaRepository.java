package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.repository.jpa.entity.CategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryJpaRepository extends JpaRepository<CategoryEntity, UUID> {
    List<CategoryEntity> findAllByOrderBySortOrderAscNameAsc();
    List<CategoryEntity> findAllByActiveTrueOrderBySortOrderAscNameAsc();
    Optional<CategoryEntity> findBySlug(String slug);
    boolean existsBySlug(String slug);
    boolean existsBySlugAndIdNot(String slug, UUID id);
}
