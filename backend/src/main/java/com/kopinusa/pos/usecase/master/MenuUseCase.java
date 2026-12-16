package com.kopinusa.pos.usecase.master;

import com.kopinusa.pos.domain.enums.ModifierSelectionType;
import com.kopinusa.pos.domain.exception.ConflictException;
import com.kopinusa.pos.domain.exception.ResourceNotFoundException;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.ModifierGroup;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.model.ProductModifier;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.BranchStockRepository;
import com.kopinusa.pos.domain.repository.CategoryRepository;
import com.kopinusa.pos.domain.repository.ProductRepository;
import com.kopinusa.pos.usecase.security.BranchGuard.BranchContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class MenuUseCase {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BranchRepository branchRepository;
    private final BranchStockRepository branchStockRepository;

    public MenuUseCase(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            BranchRepository branchRepository,
            BranchStockRepository branchStockRepository
    ) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.branchRepository = branchRepository;
        this.branchStockRepository = branchStockRepository;
    }

    public record MenuItemView(Product product, int stockQty) {
    }

    public record ModifierInput(
            String name,
            long priceDelta,
            boolean isDefault,
            boolean active,
            int sortOrder
    ) {
    }

    public record ModifierGroupInput(
            String name,
            ModifierSelectionType selectionType,
            boolean required,
            int sortOrder,
            List<ModifierInput> modifiers
    ) {
    }

    public record MenuCommand(
            UUID categoryId,
            String sku,
            String slug,
            String name,
            String description,
            long sellingPrice,
            long costPrice,
            int lowStockThreshold,
            String imagePath,
            int promoDiscountPercent,
            boolean active,
            List<ModifierGroupInput> modifierGroups
    ) {
    }

    public List<MenuItemView> listMenus(UUID categoryId, boolean activeOnly, BranchContext branchContext) {
        List<Product> products = productRepository.findAllWithModifiers(categoryId, activeOnly);
        List<UUID> productIds = products.stream().map(Product::id).toList();
        Map<UUID, Integer> stockMap = branchContext.allBranches()
                ? branchStockRepository.findTotalStockQtyByProductIds(productIds)
                : branchStockRepository.findStockQtyByBranchIdAndProductIds(branchContext.branchId(), productIds);

        return products.stream()
                .map(p -> new MenuItemView(p, stockMap.getOrDefault(p.id(), 0)))
                .toList();
    }

    public MenuItemView getMenu(UUID id, BranchContext branchContext) {
        Product product = productRepository.findByIdWithModifiers(id)
                .orElseThrow(() -> new ResourceNotFoundException("MENU_NOT_FOUND", "Menu item not found"));

        Map<UUID, Integer> stockMap = branchContext.allBranches()
                ? branchStockRepository.findTotalStockQtyByProductIds(List.of(id))
                : branchStockRepository.findStockQtyByBranchIdAndProductIds(branchContext.branchId(), List.of(id));

        return new MenuItemView(product, stockMap.getOrDefault(id, 0));
    }

    @Transactional
    public Product createMenu(MenuCommand cmd) {
        categoryRepository.findById(cmd.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("CATEGORY_NOT_FOUND", "Category not found"));

        String normalizedSku = cmd.sku().trim().toUpperCase();
        String normalizedSlug = cmd.slug().trim().toLowerCase();

        if (productRepository.existsBySku(normalizedSku)) {
            throw new ConflictException("MENU_SKU_EXISTS", "Menu SKU already exists");
        }
        if (productRepository.existsBySlug(normalizedSlug)) {
            throw new ConflictException("MENU_SLUG_EXISTS", "Menu slug already exists");
        }

        Product product = new Product(
                null,
                cmd.categoryId(),
                normalizedSku,
                normalizedSlug,
                cmd.name().trim(),
                cmd.description(),
                cmd.sellingPrice(),
                cmd.costPrice(),
                cmd.lowStockThreshold(),
                cmd.imagePath(),
                cmd.promoDiscountPercent(),
                cmd.active(),
                null,
                null,
                toModifierGroups(cmd.modifierGroups())
        );

        Product saved = productRepository.save(product);
        for (Branch branch : branchRepository.findAll()) {
            branchStockRepository.ensureStockRow(branch.id(), saved.id(), 0);
        }
        return saved;
    }

    @Transactional
    public Product updateMenu(UUID id, MenuCommand cmd) {
        Product existing = productRepository.findByIdWithModifiers(id)
                .orElseThrow(() -> new ResourceNotFoundException("MENU_NOT_FOUND", "Menu item not found"));

        categoryRepository.findById(cmd.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("CATEGORY_NOT_FOUND", "Category not found"));

        String normalizedSku = cmd.sku().trim().toUpperCase();
        String normalizedSlug = cmd.slug().trim().toLowerCase();

        if (productRepository.existsBySkuAndIdNot(normalizedSku, id)) {
            throw new ConflictException("MENU_SKU_EXISTS", "Menu SKU already exists");
        }
        if (productRepository.existsBySlugAndIdNot(normalizedSlug, id)) {
            throw new ConflictException("MENU_SLUG_EXISTS", "Menu slug already exists");
        }

        Product updated = new Product(
                existing.id(),
                cmd.categoryId(),
                normalizedSku,
                normalizedSlug,
                cmd.name().trim(),
                cmd.description(),
                cmd.sellingPrice(),
                cmd.costPrice(),
                cmd.lowStockThreshold(),
                cmd.imagePath(),
                cmd.promoDiscountPercent(),
                cmd.active(),
                existing.createdAt(),
                existing.updatedAt(),
                toModifierGroups(cmd.modifierGroups())
        );
        return productRepository.save(updated);
    }

    @Transactional
    public void deleteMenu(UUID id) {
        Product existing = productRepository.findByIdWithModifiers(id)
                .orElseThrow(() -> new ResourceNotFoundException("MENU_NOT_FOUND", "Menu item not found"));

        Product archived = new Product(
                existing.id(),
                existing.categoryId(),
                existing.sku(),
                existing.slug(),
                existing.name(),
                existing.description(),
                existing.sellingPrice(),
                existing.costPrice(),
                existing.lowStockThreshold(),
                existing.imagePath(),
                existing.promoDiscountPercent(),
                false,
                existing.createdAt(),
                existing.updatedAt(),
                existing.modifierGroups()
        );
        productRepository.save(archived);
    }

    private List<ModifierGroup> toModifierGroups(List<ModifierGroupInput> inputs) {
        if (inputs == null) {
            return List.of();
        }
        return inputs.stream()
                .map(g -> new ModifierGroup(
                        null,
                        null,
                        g.name().trim(),
                        g.selectionType(),
                        g.required(),
                        g.sortOrder(),
                        g.modifiers() == null ? List.of() : g.modifiers().stream()
                                .map(m -> new ProductModifier(
                                        null,
                                        null,
                                        m.name().trim(),
                                        m.priceDelta(),
                                        m.isDefault(),
                                        m.active(),
                                        m.sortOrder()
                                ))
                                .toList()
                ))
                .toList();
    }
}
