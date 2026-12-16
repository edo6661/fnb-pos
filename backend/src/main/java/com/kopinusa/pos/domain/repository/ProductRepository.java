package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.model.Product;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository {
    List<Product> findAllWithModifiers(UUID categoryId, boolean activeOnly);
    Optional<Product> findByIdWithModifiers(UUID id);
    boolean existsBySku(String sku);
    boolean existsBySkuAndIdNot(String sku, UUID id);
    boolean existsBySlug(String slug);
    boolean existsBySlugAndIdNot(String slug, UUID id);
    Product save(Product product);
    void deleteById(UUID id);
    long count();
}
