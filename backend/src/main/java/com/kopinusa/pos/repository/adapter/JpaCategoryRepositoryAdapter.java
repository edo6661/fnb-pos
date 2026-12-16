package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.model.Category;
import com.kopinusa.pos.domain.repository.CategoryRepository;
import com.kopinusa.pos.repository.jpa.CategoryJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.CategoryEntity;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaCategoryRepositoryAdapter implements CategoryRepository {

    private final CategoryJpaRepository jpaRepository;

    public JpaCategoryRepositoryAdapter(CategoryJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public List<Category> findAllOrdered(boolean activeOnly) {
        List<CategoryEntity> entities = activeOnly
                ? jpaRepository.findAllByActiveTrueOrderBySortOrderAscNameAsc()
                : jpaRepository.findAllByOrderBySortOrderAscNameAsc();
        return entities.stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<Category> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<Category> findBySlug(String slug) {
        return jpaRepository.findBySlug(slug).map(this::toDomain);
    }

    @Override
    public boolean existsBySlug(String slug) {
        return jpaRepository.existsBySlug(slug);
    }

    @Override
    public boolean existsBySlugAndIdNot(String slug, UUID id) {
        return jpaRepository.existsBySlugAndIdNot(slug, id);
    }

    @Override
    public Category save(Category category) {
        CategoryEntity entity = category.id() != null
                ? jpaRepository.findById(category.id()).orElseGet(CategoryEntity::new)
                : new CategoryEntity();
        entity.setSlug(category.slug());
        entity.setName(category.name());
        entity.setSortOrder(category.sortOrder());
        entity.setActive(category.active());
        return toDomain(jpaRepository.save(entity));
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }

    @Override
    public long count() {
        return jpaRepository.count();
    }

    private Category toDomain(CategoryEntity e) {
        return new Category(
                e.getId(), e.getSlug(), e.getName(), e.getSortOrder(),
                e.isActive(), e.getCreatedAt(), e.getUpdatedAt()
        );
    }
}
