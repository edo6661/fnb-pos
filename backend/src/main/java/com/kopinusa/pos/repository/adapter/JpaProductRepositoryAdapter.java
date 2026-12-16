package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.model.ModifierGroup;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.model.ProductModifier;
import com.kopinusa.pos.domain.repository.ProductRepository;
import com.kopinusa.pos.repository.jpa.ProductJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.ModifierGroupEntity;
import com.kopinusa.pos.repository.jpa.entity.ProductEntity;
import com.kopinusa.pos.repository.jpa.entity.ProductModifierEntity;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaProductRepositoryAdapter implements ProductRepository {

    private final ProductJpaRepository jpaRepository;

    public JpaProductRepositoryAdapter(ProductJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Product> findAllWithModifiers(UUID categoryId, boolean activeOnly) {
        List<ProductEntity> entities;
        if (categoryId != null) {
            entities = activeOnly
                    ? jpaRepository.findAllByCategoryIdAndActiveTrueOrderByNameAsc(categoryId)
                    : jpaRepository.findAllByCategoryIdOrderByNameAsc(categoryId);
        } else {
            entities = activeOnly
                    ? jpaRepository.findAllByActiveTrueOrderByNameAsc()
                    : jpaRepository.findAllByOrderByNameAsc();
        }
        return entities.stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Product> findByIdWithModifiers(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public boolean existsBySku(String sku) {
        return jpaRepository.existsBySku(sku);
    }

    @Override
    public boolean existsBySkuAndIdNot(String sku, UUID id) {
        return jpaRepository.existsBySkuAndIdNot(sku, id);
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
    @Transactional
    public Product save(Product product) {
        ProductEntity entity = product.id() != null
                ? jpaRepository.findById(product.id()).orElseGet(ProductEntity::new)
                : new ProductEntity();
        entity.setCategoryId(product.categoryId());
        entity.setSku(product.sku());
        entity.setSlug(product.slug());
        entity.setName(product.name());
        entity.setDescription(product.description());
        entity.setSellingPrice(product.sellingPrice());
        entity.setCostPrice(product.costPrice());
        entity.setLowStockThreshold(product.lowStockThreshold());
        entity.setImagePath(product.imagePath());
        entity.setPromoDiscountPercent(product.promoDiscountPercent());
        entity.setActive(product.active());

        // replace modifier tree cleanly on save so owner edits stay atomic
        entity.getModifierGroups().clear();
        if (product.modifierGroups() != null) {
            for (ModifierGroup group : product.modifierGroups()) {
                ModifierGroupEntity groupEntity = new ModifierGroupEntity();
                groupEntity.setProduct(entity);
                groupEntity.setName(group.name());
                groupEntity.setSelectionType(group.selectionType());
                groupEntity.setRequired(group.required());
                groupEntity.setSortOrder(group.sortOrder());

                if (group.modifiers() != null) {
                    for (ProductModifier mod : group.modifiers()) {
                        ProductModifierEntity modEntity = new ProductModifierEntity();
                        modEntity.setModifierGroup(groupEntity);
                        modEntity.setName(mod.name());
                        modEntity.setPriceDelta(mod.priceDelta());
                        modEntity.setDefault(mod.isDefault());
                        modEntity.setActive(mod.active());
                        modEntity.setSortOrder(mod.sortOrder());
                        groupEntity.getModifiers().add(modEntity);
                    }
                }
                entity.getModifierGroups().add(groupEntity);
            }
        }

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

    private Product toDomain(ProductEntity e) {
        List<ModifierGroup> groups = e.getModifierGroups().stream()
                .map(g -> new ModifierGroup(
                        g.getId(),
                        e.getId(),
                        g.getName(),
                        g.getSelectionType(),
                        g.isRequired(),
                        g.getSortOrder(),
                        g.getModifiers().stream()
                                .map(m -> new ProductModifier(
                                        m.getId(),
                                        g.getId(),
                                        m.getName(),
                                        m.getPriceDelta(),
                                        m.isDefault(),
                                        m.isActive(),
                                        m.getSortOrder()
                                ))
                                .toList()
                ))
                .toList();

        return new Product(
                e.getId(), e.getCategoryId(), e.getSku(), e.getSlug(), e.getName(),
                e.getDescription(), e.getSellingPrice(), e.getCostPrice(),
                e.getLowStockThreshold(), e.getImagePath(), e.getPromoDiscountPercent(),
                e.isActive(), e.getCreatedAt(), e.getUpdatedAt(), groups
        );
    }
}
