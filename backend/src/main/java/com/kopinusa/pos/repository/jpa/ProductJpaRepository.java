package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.repository.jpa.entity.ProductEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProductJpaRepository extends JpaRepository<ProductEntity, UUID> {
    List<ProductEntity> findAllByOrderByNameAsc();
    List<ProductEntity> findAllByActiveTrueOrderByNameAsc();
    List<ProductEntity> findAllByCategoryIdOrderByNameAsc(UUID categoryId);
    List<ProductEntity> findAllByCategoryIdAndActiveTrueOrderByNameAsc(UUID categoryId);
    boolean existsBySku(String sku);
    boolean existsBySkuAndIdNot(String sku, UUID id);
    boolean existsBySlug(String slug);
    boolean existsBySlugAndIdNot(String slug, UUID id);
}
