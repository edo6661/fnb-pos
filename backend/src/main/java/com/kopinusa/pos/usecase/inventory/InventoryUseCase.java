package com.kopinusa.pos.usecase.inventory;

import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.domain.enums.StockMutationType;
import com.kopinusa.pos.domain.exception.BusinessRuleException;
import com.kopinusa.pos.domain.exception.ResourceNotFoundException;
import com.kopinusa.pos.domain.model.AuditLog;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.BranchStock;
import com.kopinusa.pos.domain.model.Category;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.model.StockMutation;
import com.kopinusa.pos.domain.model.User;
import com.kopinusa.pos.domain.repository.AuditLogRepository;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.BranchStockRepository;
import com.kopinusa.pos.domain.repository.CategoryRepository;
import com.kopinusa.pos.domain.repository.ProductRepository;
import com.kopinusa.pos.domain.repository.StockMutationRepository;
import com.kopinusa.pos.domain.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class InventoryUseCase {

    private static final ZoneId WIB_ZONE = ZoneId.of("Asia/Jakarta");

    private final BranchStockRepository branchStockRepository;
    private final StockMutationRepository stockMutationRepository;
    private final AuditLogRepository auditLogRepository;
    private final BranchRepository branchRepository;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public InventoryUseCase(
            BranchStockRepository branchStockRepository,
            StockMutationRepository stockMutationRepository,
            AuditLogRepository auditLogRepository,
            BranchRepository branchRepository,
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            UserRepository userRepository,
            ObjectMapper objectMapper
    ) {
        this.branchStockRepository = branchStockRepository;
        this.stockMutationRepository = stockMutationRepository;
        this.auditLogRepository = auditLogRepository;
        this.branchRepository = branchRepository;
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    public record InventoryStockItem(
            UUID branchId,
            String branchName,
            UUID productId,
            String sku,
            String productName,
            UUID categoryId,
            String categoryName,
            long costPrice,
            long sellingPrice,
            int stockQty,
            int lowStockThreshold,
            boolean lowStock,
            boolean active,
            Instant updatedAt
    ) {
    }

    public record EnrichedStockMutation(
            StockMutation mutation,
            String branchName,
            String productName,
            String sku,
            String actorName
    ) {
    }

    public record OpnameItemCommand(
            UUID productId,
            int physicalStock,
            String notes
    ) {
    }

    public record OpnameItemResult(
            UUID productId,
            String sku,
            String productName,
            int systemStock,
            int physicalStock,
            int variance,
            long unitCostPrice,
            long financialVariance
    ) {
    }

    public record StockOpnameResult(
            String referenceId,
            UUID branchId,
            String branchName,
            long totalFinancialVariance,
            int adjustedItemCount,
            List<OpnameItemResult> items,
            Instant createdAt
    ) {
    }

    @Transactional(readOnly = true)
    public List<InventoryStockItem> listStocks(UUID branchIdOrNull, boolean lowStockOnly, String search) {
        List<Branch> branches = branchIdOrNull != null
                ? List.of(branchRepository.findById(branchIdOrNull)
                .orElseThrow(() -> new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found")))
                : branchRepository.findAll();

        List<Product> products = productRepository.findAllWithModifiers(null, false);
        Map<UUID, String> categoryNames = new HashMap<>();
        for (Category category : categoryRepository.findAllOrdered(false)) {
            categoryNames.put(category.id(), category.name());
        }

        List<BranchStock> stocks = branchIdOrNull != null
                ? branchStockRepository.findAllByBranchId(branchIdOrNull)
                : branchStockRepository.findAll();
        Map<String, BranchStock> stockMap = new HashMap<>();
        for (BranchStock s : stocks) {
            stockMap.put(s.branchId() + ":" + s.productId(), s);
        }

        String q = search != null ? search.trim().toLowerCase(Locale.ROOT) : "";
        List<InventoryStockItem> result = new ArrayList<>();

        for (Branch branch : branches) {
            for (Product product : products) {
                if (!q.isEmpty()) {
                    boolean matchesName = product.name().toLowerCase(Locale.ROOT).contains(q);
                    boolean matchesSku = product.sku().toLowerCase(Locale.ROOT).contains(q);
                    if (!matchesName && !matchesSku) {
                        continue;
                    }
                }
                BranchStock stock = stockMap.get(branch.id() + ":" + product.id());
                int qty = stock != null ? stock.stockQty() : 0;
                boolean lowStock = qty <= product.lowStockThreshold();
                if (lowStockOnly && !lowStock) {
                    continue;
                }
                result.add(new InventoryStockItem(
                        branch.id(),
                        branch.name(),
                        product.id(),
                        product.sku(),
                        product.name(),
                        product.categoryId(),
                        categoryNames.getOrDefault(product.categoryId(), ""),
                        product.costPrice(),
                        product.sellingPrice(),
                        qty,
                        product.lowStockThreshold(),
                        lowStock,
                        product.active(),
                        stock != null ? stock.updatedAt() : product.updatedAt()
                ));
            }
        }

        result.sort(Comparator
                .comparing(InventoryStockItem::branchName)
                .thenComparing(InventoryStockItem::productName));
        return result;
    }

    @Transactional(readOnly = true)
    public List<EnrichedStockMutation> listMutations(
            UUID branchIdOrNull,
            UUID productId,
            StockMutationType type,
            LocalDate fromDateWib,
            LocalDate toDateWib
    ) {
        Instant from = fromDateWib != null ? fromDateWib.atStartOfDay(WIB_ZONE).toInstant() : null;
        Instant to = toDateWib != null ? toDateWib.plusDays(1).atStartOfDay(WIB_ZONE).toInstant().minusNanos(1) : null;

        List<StockMutation> mutations = stockMutationRepository.findFiltered(branchIdOrNull, productId, type, from, to);

        Map<UUID, String> branchNames = new HashMap<>();
        for (Branch b : branchRepository.findAll()) {
            branchNames.put(b.id(), b.name());
        }
        Map<UUID, Product> productMap = new HashMap<>();
        for (Product p : productRepository.findAllWithModifiers(null, false)) {
            productMap.put(p.id(), p);
        }
        Map<UUID, String> userNames = new HashMap<>();

        return mutations.stream().map(m -> {
            Product product = productMap.get(m.productId());
            String actorName = m.actorUserId() != null
                    ? userNames.computeIfAbsent(m.actorUserId(), id -> userRepository.findById(id).map(User::fullName).orElse(""))
                    : null;
            return new EnrichedStockMutation(
                    m,
                    branchNames.getOrDefault(m.branchId(), ""),
                    product != null ? product.name() : "",
                    product != null ? product.sku() : "",
                    actorName
            );
        }).toList();
    }

    @Transactional
    public EnrichedStockMutation restock(
            UUID branchId,
            UUID actorUserId,
            UUID productId,
            int qty,
            String notes
    ) {
        if (qty <= 0) {
            throw new BusinessRuleException("INVALID_RESTOCK_QTY", "Restock quantity must be positive");
        }
        branchRepository.lockForUpdate(branchId);
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found"));
        Product product = productRepository.findByIdWithModifiers(productId)
                .orElseThrow(() -> new ResourceNotFoundException("PRODUCT_NOT_FOUND", "Product not found"));

        branchStockRepository.ensureStockRow(branchId, productId, 0);
        int stockBefore = branchStockRepository.findStockQty(branchId, productId).orElse(0);
        branchStockRepository.addStock(branchId, productId, qty);
        int stockAfter = stockBefore + qty;

        String referenceId = "RESTOCK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        StockMutation saved = stockMutationRepository.save(new StockMutation(
                null,
                branchId,
                productId,
                actorUserId,
                StockMutationType.STOCK_IN,
                qty,
                stockBefore,
                stockAfter,
                product.costPrice(),
                referenceId,
                notes != null && !notes.isBlank() ? notes.trim() : null,
                null
        ));

        String actorName = actorUserId != null
                ? userRepository.findById(actorUserId).map(User::fullName).orElse("")
                : null;
        return new EnrichedStockMutation(saved, branch.name(), product.name(), product.sku(), actorName);
    }

    @Transactional
    public StockOpnameResult opname(
            UUID branchId,
            UUID actorUserId,
            String batchNotes,
            List<OpnameItemCommand> items
    ) {
        if (items == null || items.isEmpty()) {
            throw new BusinessRuleException("EMPTY_OPNAME_ITEMS", "At least one product is required for stock opname");
        }
        branchRepository.lockForUpdate(branchId);
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found"));

        Set<UUID> seenProductIds = new HashSet<>();
        for (OpnameItemCommand item : items) {
            if (!seenProductIds.add(item.productId())) {
                throw new BusinessRuleException("DUPLICATE_OPNAME_PRODUCT", "Duplicate product in opname submission");
            }
            if (item.physicalStock() < 0) {
                throw new BusinessRuleException("INVALID_PHYSICAL_STOCK", "Physical stock cannot be negative");
            }
        }

        String referenceId = "OPNAME-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String cleanBatchNotes = batchNotes != null && !batchNotes.isBlank() ? batchNotes.trim() : null;

        List<OpnameItemResult> itemResults = new ArrayList<>();
        List<StockMutation> mutationsToSave = new ArrayList<>();
        List<Map<String, Object>> beforeList = new ArrayList<>();
        List<Map<String, Object>> afterList = new ArrayList<>();

        long totalFinancialVariance = 0L;
        int adjustedCount = 0;

        for (OpnameItemCommand item : items) {
            Product product = productRepository.findByIdWithModifiers(item.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("PRODUCT_NOT_FOUND", "Product not found"));

            branchStockRepository.ensureStockRow(branchId, product.id(), 0);
            int systemStock = branchStockRepository.findStockQty(branchId, product.id()).orElse(0);
            int physicalStock = item.physicalStock();
            int variance = physicalStock - systemStock;
            long financialVariance = (long) variance * product.costPrice();
            totalFinancialVariance += financialVariance;

            if (variance != 0) {
                adjustedCount++;
                branchStockRepository.setStockQty(branchId, product.id(), physicalStock);
                String itemNotes = item.notes() != null && !item.notes().isBlank() ? item.notes().trim() : cleanBatchNotes;
                mutationsToSave.add(new StockMutation(
                        null,
                        branchId,
                        product.id(),
                        actorUserId,
                        StockMutationType.OPNAME_ADJUSTMENT,
                        variance,
                        systemStock,
                        physicalStock,
                        product.costPrice(),
                        referenceId,
                        itemNotes,
                        null
                ));
            }

            itemResults.add(new OpnameItemResult(
                    product.id(),
                    product.sku(),
                    product.name(),
                    systemStock,
                    physicalStock,
                    variance,
                    product.costPrice(),
                    financialVariance
            ));

            Map<String, Object> beforeEntry = new LinkedHashMap<>();
            beforeEntry.put("productId", product.id().toString());
            beforeEntry.put("sku", product.sku());
            beforeEntry.put("stockQty", systemStock);
            beforeList.add(beforeEntry);

            Map<String, Object> afterEntry = new LinkedHashMap<>();
            afterEntry.put("productId", product.id().toString());
            afterEntry.put("sku", product.sku());
            afterEntry.put("stockQty", physicalStock);
            afterEntry.put("variance", variance);
            afterEntry.put("financialVariance", financialVariance);
            afterList.add(afterEntry);
        }

        if (!mutationsToSave.isEmpty()) {
            stockMutationRepository.saveAll(mutationsToSave);
        }

        Map<String, Object> beforeState = new LinkedHashMap<>();
        beforeState.put("items", beforeList);

        Map<String, Object> afterState = new LinkedHashMap<>();
        afterState.put("items", afterList);
        afterState.put("totalFinancialVariance", totalFinancialVariance);
        afterState.put("adjustedItemCount", adjustedCount);

        AuditLog savedAudit = auditLogRepository.save(new AuditLog(
                null,
                branchId,
                AuditEventType.STOCK_OPNAME,
                actorUserId,
                null,
                referenceId,
                cleanBatchNotes,
                toJson(beforeState),
                toJson(afterState),
                null
        ));

        return new StockOpnameResult(
                referenceId,
                branchId,
                branch.name(),
                totalFinancialVariance,
                adjustedCount,
                itemResults,
                savedAudit.createdAt()
        );
    }

    private String toJson(Object value) {
        return objectMapper.writeValueAsString(value);
    }
}
