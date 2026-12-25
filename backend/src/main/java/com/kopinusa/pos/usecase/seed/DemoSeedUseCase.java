package com.kopinusa.pos.usecase.seed;

import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.domain.enums.ModifierSelectionType;
import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.enums.OrderType;
import com.kopinusa.pos.domain.enums.PaymentMethod;
import com.kopinusa.pos.domain.enums.ShiftStatus;
import com.kopinusa.pos.domain.enums.StockMutationType;
import com.kopinusa.pos.domain.enums.TableStatus;
import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.domain.enums.WebhookSignatureStatus;
import com.kopinusa.pos.domain.model.AuditLog;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.Category;
import com.kopinusa.pos.domain.model.DiningTable;
import com.kopinusa.pos.domain.model.ModifierGroup;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.domain.model.OrderItem;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.model.ProductModifier;
import com.kopinusa.pos.domain.model.Shift;
import com.kopinusa.pos.domain.model.StockMutation;
import com.kopinusa.pos.domain.model.User;
import com.kopinusa.pos.domain.model.WebhookLog;
import com.kopinusa.pos.domain.repository.AuditLogRepository;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.BranchStockRepository;
import com.kopinusa.pos.domain.repository.CategoryRepository;
import com.kopinusa.pos.domain.repository.DiningTableRepository;
import com.kopinusa.pos.domain.repository.OrderRepository;
import com.kopinusa.pos.domain.repository.ProductRepository;
import com.kopinusa.pos.domain.repository.ShiftRepository;
import com.kopinusa.pos.domain.repository.StockMutationRepository;
import com.kopinusa.pos.domain.repository.UserRepository;
import com.kopinusa.pos.domain.repository.WebhookLogRepository;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

@Service
public class DemoSeedUseCase {

    private static final ZoneId WIB_ZONE = ZoneId.of("Asia/Jakarta");
    private static final DateTimeFormatter ORDER_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final EntityManager entityManager;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final BranchStockRepository branchStockRepository;
    private final DiningTableRepository diningTableRepository;
    private final ShiftRepository shiftRepository;
    private final OrderRepository orderRepository;
    private final StockMutationRepository stockMutationRepository;
    private final WebhookLogRepository webhookLogRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final String supervisorDemoPin;

    public DemoSeedUseCase(
            EntityManager entityManager,
            BranchRepository branchRepository,
            UserRepository userRepository,
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            BranchStockRepository branchStockRepository,
            DiningTableRepository diningTableRepository,
            ShiftRepository shiftRepository,
            OrderRepository orderRepository,
            StockMutationRepository stockMutationRepository,
            WebhookLogRepository webhookLogRepository,
            AuditLogRepository auditLogRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.security.supervisor-demo-pin:1234}") String supervisorDemoPin
    ) {
        this.entityManager = entityManager;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.branchStockRepository = branchStockRepository;
        this.diningTableRepository = diningTableRepository;
        this.shiftRepository = shiftRepository;
        this.orderRepository = orderRepository;
        this.stockMutationRepository = stockMutationRepository;
        this.webhookLogRepository = webhookLogRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.supervisorDemoPin = supervisorDemoPin;
    }

    public record DemoResetSummary(
            int branches,
            int products,
            int ordersSeeded,
            int shiftsSeeded,
            String timezone,
            Instant resetAt
    ) {
    }

    @Transactional
    public void seedIfEmpty() {
        SeedContext ctx = ensureCoreMasterData();
        long orderCount = ((Number) entityManager.createNativeQuery("SELECT COUNT(*) FROM orders").getSingleResult()).longValue();
        if (orderCount == 0L) {
            seed30DayHistory(ctx);
        }
    }

    @Transactional
    public DemoResetSummary resetDemoData() {
        // wipe transactional & demo-mutable tables in fk-safe order while preserving branches/users
        entityManager.createNativeQuery("DELETE FROM audit_logs").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM webhook_logs").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM stock_mutations").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM order_item_modifiers").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM order_items").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM orders").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM shifts").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM dining_tables").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM branch_stocks").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM product_modifiers").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM modifier_groups").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM products").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM categories").executeUpdate();
        entityManager.flush();

        SeedContext ctx = ensureCoreMasterData();
        HistoryCounts counts = seed30DayHistory(ctx);

        return new DemoResetSummary(
                2,
                ctx.productsBySlug().size(),
                counts.orders(),
                counts.shifts(),
                WIB_ZONE.getId(),
                Instant.now()
        );
    }

    private record SeedContext(
            Branch bsd,
            Branch kemang,
            User cashierBsd,
            User cashierKemang,
            User owner,
            Map<String, Product> productsBySlug,
            List<DiningTable> bsdTables,
            List<DiningTable> kemangTables
    ) {
    }

    private record HistoryCounts(int orders, int shifts) {
    }

    private SeedContext ensureCoreMasterData() {
        Branch bsd = branchRepository.findByCode("BSD").orElseGet(() -> branchRepository.save(new Branch(
                null, "BSD", "Cabang BSD",
                "Jl. BSD Green Office Park No. 12, Tangerang", "021-555-0101",
                "Asia/Jakarta", true, null, null
        )));

        Branch kemang = branchRepository.findByCode("KEMANG").orElseGet(() -> branchRepository.save(new Branch(
                null, "KEMANG", "Cabang Kemang",
                "Jl. Kemang Raya No. 48, Jakarta Selatan", "021-555-0202",
                "Asia/Jakarta", true, null, null
        )));

        if (userRepository.count() == 0) {
            String demoPasswordHash = passwordEncoder.encode("kopinusa123");
            String pinHash = passwordEncoder.encode(supervisorDemoPin);

            userRepository.save(new User(
                    null, bsd.id(), "cashier_bsd", "cashier.bsd@kopinusa.id",
                    "Cashier Cabang BSD", demoPasswordHash, UserRole.CASHIER, null,
                    true, null, null
            ));
            userRepository.save(new User(
                    null, kemang.id(), "cashier_kemang", "cashier.kemang@kopinusa.id",
                    "Cashier Cabang Kemang", demoPasswordHash, UserRole.CASHIER, null,
                    true, null, null
            ));
            userRepository.save(new User(
                    null, null, "owner", "owner@kopinusa.id",
                    "Owner / Manager", demoPasswordHash, UserRole.OWNER, pinHash,
                    true, null, null
            ));
        }

        User cashierBsd = userRepository.findByUsername("cashier_bsd").orElseThrow();
        User cashierKemang = userRepository.findByUsername("cashier_kemang").orElseThrow();
        User owner = userRepository.findByUsername("owner").orElseThrow();

        Map<String, Category> categories = ensureCategories();
        Map<String, Product> productsBySlug = ensureCuratedProducts(categories, bsd, kemang);
        List<DiningTable> bsdTables = ensureTablesForBranch(bsd.id());
        List<DiningTable> kemangTables = ensureTablesForBranch(kemang.id());

        return new SeedContext(bsd, kemang, cashierBsd, cashierKemang, owner, productsBySlug, bsdTables, kemangTables);
    }

    private Map<String, Category> ensureCategories() {
        List<Category> existing = categoryRepository.findAllOrdered(false);
        Map<String, Category> map = new LinkedHashMap<>();
        for (Category c : existing) {
            map.put(c.slug(), c);
        }
        map.computeIfAbsent("coffee", s -> categoryRepository.save(new Category(null, "coffee", "Coffee", 1, true, null, null)));
        map.computeIfAbsent("non-coffee", s -> categoryRepository.save(new Category(null, "non-coffee", "Non-Coffee", 2, true, null, null)));
        map.computeIfAbsent("pastry", s -> categoryRepository.save(new Category(null, "pastry", "Pastry", 3, true, null, null)));
        map.computeIfAbsent("main-course", s -> categoryRepository.save(new Category(null, "main-course", "Main Course", 4, true, null, null)));
        return map;
    }

    private Map<String, Product> ensureCuratedProducts(
            Map<String, Category> categories,
            Branch bsd,
            Branch kemang
    ) {
        Map<String, Product> bySlug = new LinkedHashMap<>();
        for (Product existing : productRepository.findAllWithModifiers(null, false)) {
            bySlug.put(existing.slug(), existing);
        }

        List<ProductSpec> specs = List.of(
                // Coffee (6)
                new ProductSpec("coffee", "KN-COF-001", "kopi-susu-gula-aren", "Kopi Susu Gula Aren",
                        "House signature espresso with organic palm sugar and fresh milk", 28_000L, 11_000L, 38, drinkModifiers()),
                new ProductSpec("coffee", "KN-COF-002", "americano-arabika", "Americano Arabika",
                        "Double ristretto arabica single origin", 24_000L, 8_500L, 32, drinkModifiers()),
                new ProductSpec("coffee", "KN-COF-003", "caramel-macchiato", "Caramel Macchiato",
                        "Velvety steamed milk layered with espresso and salted caramel", 36_000L, 14_000L, 2, drinkModifiers()),
                new ProductSpec("coffee", "KN-COF-004", "cappuccino-klasik", "Cappuccino Klasik",
                        "Balanced double shot espresso with silky microfoam", 32_000L, 12_000L, 24, sizeOnlyModifiers()),
                new ProductSpec("coffee", "KN-COF-005", "espresso-tonic", "Espresso Tonic Citrus",
                        "Chilled single-origin espresso over craft tonic and yuzu zest", 34_000L, 12_500L, 20, iceOnlyModifiers()),
                new ProductSpec("coffee", "KN-COF-006", "v60-gayo-pour-over", "V60 Gayo Pour Over",
                        "Hand-brewed Aceh Gayo washed filter coffee with citrus notes", 35_000L, 13_000L, 0, List.of()),

                // Non-Coffee (4)
                new ProductSpec("non-coffee", "KN-NCF-001", "matcha-latte-uji", "Matcha Latte Uji",
                        "Ceremonial Uji matcha whisked with steamed milk", 34_000L, 14_500L, 3, drinkModifiers()),
                new ProductSpec("non-coffee", "KN-NCF-002", "chocolate-valrhona", "Signature Dark Chocolate",
                        "70% dark cocoa ganache blended with creamy fresh milk", 33_000L, 14_000L, 26, drinkModifiers()),
                new ProductSpec("non-coffee", "KN-NCF-003", "lychee-yakult-sparkling", "Lychee Tea Sparkling",
                        "Fragrant jasmine green tea with whole lychee and sparkling soda", 29_000L, 10_500L, 22, iceOnlyModifiers()),
                new ProductSpec("non-coffee", "KN-NCF-004", "chai-oat-latte", "Spiced Chai Oat Latte",
                        "House-steeped cardamom cinnamon chai with barista oat milk", 35_000L, 15_000L, 19, sizeOnlyModifiers()),

                // Pastry (4)
                new ProductSpec("pastry", "KN-PAS-001", "butter-croissant", "Butter Croissant",
                        "Flaky French-butter laminated croissant baked fresh daily", 26_000L, 12_000L, 30, warmingModifiers()),
                new ProductSpec("pastry", "KN-PAS-002", "pain-au-chocolat", "Pain au Chocolat",
                        "Crisp butter pastry filled with two batons of dark chocolate", 29_000L, 13_500L, 20, warmingModifiers()),
                new ProductSpec("pastry", "KN-PAS-003", "burnt-cheesecake", "Basque Burnt Cheesecake",
                        "Caramelized crust cheesecake with rich creamy center", 42_000L, 19_000L, 1, List.of()),
                new ProductSpec("pastry", "KN-PAS-004", "almond-danish", "Almond Danish",
                        "Toasted sliced almonds over frangipane-filled flaky pastry", 31_000L, 14_000L, 18, warmingModifiers()),

                // Main Course (4)
                new ProductSpec("main-course", "KN-MNC-001", "nasi-goreng-kopinusa", "Nasi Goreng KopiNusa",
                        "Smoky Indonesian fried rice with sunny-side egg and satay skewer", 48_000L, 21_000L, 22, spiceModifiers()),
                new ProductSpec("main-course", "KN-MNC-002", "chicken-katsu-curry", "Chicken Katsu Curry",
                        "Crispy panko chicken breast over steamed rice and Japanese curry", 54_000L, 24_000L, 18, spiceModifiers()),
                new ProductSpec("main-course", "KN-MNC-003", "truffle-mushroom-pasta", "Truffle Cream Pasta",
                        "Fettuccine tossed in roasted champignon and black truffle cream", 58_000L, 25_500L, 16, List.of()),
                new ProductSpec("main-course", "KN-MNC-004", "beef-rice-bowl-teriyaki", "Beef Teriyaki Bowl",
                        "Seared US beef slices glazed in house teriyaki with onsen egg", 56_000L, 26_000L, 15, List.of())
        );

        for (ProductSpec spec : specs) {
            String imagePath = "/images/menu/" + spec.slug() + ".webp";
            Product existing = bySlug.get(spec.slug());
            Product saved;
            if (existing == null) {
                Category cat = categories.get(spec.categorySlug());
                saved = productRepository.save(new Product(
                        null, cat.id(), spec.sku(), spec.slug(), spec.name(), spec.description(),
                        spec.sellingPrice(), spec.costPrice(), 5, imagePath, 0, true, null, null,
                        spec.modifierGroups()
                ));
                bySlug.put(spec.slug(), saved);
            } else {
                // ensure local webp imagePath is attached on previously bootstrapped rows
                if (existing.imagePath() == null || existing.imagePath().isBlank()) {
                    saved = productRepository.save(new Product(
                            existing.id(), existing.categoryId(), existing.sku(), existing.slug(),
                            existing.name(), existing.description(), existing.sellingPrice(),
                            existing.costPrice(), existing.lowStockThreshold(), imagePath,
                            existing.promoDiscountPercent(), existing.active(),
                            existing.createdAt(), existing.updatedAt(), existing.modifierGroups()
                    ));
                    bySlug.put(spec.slug(), saved);
                } else {
                    saved = existing;
                }
            }

            branchStockRepository.ensureStockRow(bsd.id(), saved.id(), spec.bsdStock());
            // keep kemang well-stocked for all items
            branchStockRepository.ensureStockRow(kemang.id(), saved.id(), Math.max(spec.bsdStock(), 22));
        }

        return bySlug;
    }

    private List<DiningTable> ensureTablesForBranch(UUID branchId) {
        List<DiningTable> existing = diningTableRepository.findByBranchIdOrdered(branchId, false);
        if (!existing.isEmpty()) {
            return existing;
        }
        List<DiningTable> created = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            String code = String.format("T%02d", i);
            String name = String.format("Meja %02d", i);
            created.add(diningTableRepository.save(new DiningTable(
                    null, branchId, code, name, 4, TableStatus.AVAILABLE, null, true, null, null
            )));
        }
        return created;
    }

    private HistoryCounts seed30DayHistory(SeedContext ctx) {
        LocalDate todayWib = LocalDate.now(WIB_ZONE);
        Random rng = new Random(20261217L);

        List<Product> catalog = new ArrayList<>(ctx.productsBySlug().values());
        Product kopiAren = ctx.productsBySlug().get("kopi-susu-gula-aren");
        Product croissant = ctx.productsBySlug().get("butter-croissant");
        Product americano = ctx.productsBySlug().get("americano-arabika");
        Product nasiGoreng = ctx.productsBySlug().get("nasi-goreng-kopinusa");
        Product matcha = ctx.productsBySlug().get("matcha-latte-uji");

        int totalOrders = 0;
        int totalShifts = 0;
        int orderSeq = 1;
        Map<Integer, UUID> bsdShiftByDaysAgo = new LinkedHashMap<>();

        // 1. Historical days (29 days ago down to 1 day ago)
        for (int daysAgo = 29; daysAgo >= 1; daysAgo--) {
            LocalDate dateWib = todayWib.minusDays(daysAgo);
            Instant bsdOpen = dateWib.atTime(8, 0).atZone(WIB_ZONE).toInstant();
            Instant bsdClose = dateWib.atTime(22, 0).atZone(WIB_ZONE).toInstant();

            // Yesterday (daysAgo == 1) at BSD has planted -Rp 50.000 cash shortage (Scenario 4)
            long bsdCashSales = 0L;
            List<Order> bsdDayOrders = new ArrayList<>();
            int bsdCount = 3 + rng.nextInt(3); // 3..5 orders/day
            for (int i = 0; i < bsdCount; i++) {
                int hour = 9 + (i * 3) % 12;
                int minute = 10 + rng.nextInt(45);
                Instant orderedAt = dateWib.atTime(hour, minute).atZone(WIB_ZONE).toInstant();
                boolean pairCombo = (i % 2 == 0) || (daysAgo % 3 == 0);
                List<OrderItem> items = buildOrderItems(rng, catalog, kopiAren, croissant, americano, nasiGoreng, pairCombo);
                OrderType type = (i % 2 == 0) ? OrderType.DINE_IN : OrderType.TAKE_AWAY;
                PaymentMethod pm = (i % 2 == 0) ? PaymentMethod.CASH : PaymentMethod.QRIS;
                UUID tableId = type == OrderType.DINE_IN ? ctx.bsdTables().get(i % ctx.bsdTables().size()).id() : null;

                OrderDraft draft = computeOrder(
                        ctx.bsd().id(), null, ctx.cashierBsd().id(), tableId,
                        formatOrderNum("BSD", dateWib, orderSeq++),
                        type, OrderStatus.PAID, pm, items, orderedAt, orderedAt, null, null, null
                );
                bsdDayOrders.add(draft.order());
                if (pm == PaymentMethod.CASH) {
                    bsdCashSales += draft.order().grandTotal();
                }
            }

            long bsdOpening = 500_000L;
            long bsdExpected = bsdOpening + bsdCashSales;
            long bsdActual = (daysAgo == 1) ? bsdExpected - 50_000L : bsdExpected;
            long bsdVariance = bsdActual - bsdExpected;
            String bsdNotes = (daysAgo == 1)
                    ? "Selisih kasir shift malam -Rp 50.000 (kurang setor tunai)"
                    : "Closed cleanly";

            Shift bsdShift = shiftRepository.save(new Shift(
                    null, ctx.bsd().id(), ctx.cashierBsd().id(), ShiftStatus.CLOSED,
                    bsdOpening, bsdExpected, bsdActual, bsdVariance, bsdNotes, bsdOpen, bsdClose
            ));
            bsdShiftByDaysAgo.put(daysAgo, bsdShift.id());
            totalShifts++;

            for (Order o : bsdDayOrders) {
                Order saved = orderRepository.save(withShiftId(o, bsdShift.id()));
                totalOrders++;
                if (saved.paymentMethod() == PaymentMethod.QRIS && daysAgo <= 5) {
                    saveQrisWebhook(saved, ctx.bsd().id(), false, saved.paidAt());
                }
            }

            if (daysAgo == 1) {
                auditLogRepository.save(new AuditLog(
                        null, ctx.bsd().id(), AuditEventType.SHIFT_VARIANCE,
                        ctx.cashierBsd().id(), ctx.owner().id(), bsdShift.id().toString(),
                        "Cash shortage -Rp 50.000 during closing reconciliation",
                        "{\"expectedCash\":" + bsdExpected + "}",
                        "{\"actualCash\":" + bsdActual + ",\"variance\":-50000}",
                        bsdClose
                ));
            }

            // Kemang branch orders (every day, 2..4 orders)
            Instant kemangOpen = dateWib.atTime(9, 0).atZone(WIB_ZONE).toInstant();
            Instant kemangClose = dateWib.atTime(22, 0).atZone(WIB_ZONE).toInstant();
            long kemangCashSales = 0L;
            List<Order> kemangDayOrders = new ArrayList<>();
            int kemangCount = 2 + rng.nextInt(3);
            for (int i = 0; i < kemangCount; i++) {
                int hour = 10 + (i * 3) % 11;
                int minute = 5 + rng.nextInt(50);
                Instant orderedAt = dateWib.atTime(hour, minute).atZone(WIB_ZONE).toInstant();
                boolean pairCombo = (i == 0);
                List<OrderItem> items = buildOrderItems(rng, catalog, kopiAren, croissant, americano, nasiGoreng, pairCombo);
                OrderType type = (i % 2 == 1) ? OrderType.DINE_IN : OrderType.TAKE_AWAY;
                PaymentMethod pm = (i % 3 == 0) ? PaymentMethod.CASH : PaymentMethod.QRIS;
                UUID tableId = type == OrderType.DINE_IN ? ctx.kemangTables().get(i % ctx.kemangTables().size()).id() : null;

                OrderDraft draft = computeOrder(
                        ctx.kemang().id(), null, ctx.cashierKemang().id(), tableId,
                        formatOrderNum("KEMANG", dateWib, orderSeq++),
                        type, OrderStatus.PAID, pm, items, orderedAt, orderedAt, null, null, null
                );
                kemangDayOrders.add(draft.order());
                if (pm == PaymentMethod.CASH) {
                    kemangCashSales += draft.order().grandTotal();
                }
            }

            long kOpening = 400_000L;
            long kExpected = kOpening + kemangCashSales;
            Shift kShift = shiftRepository.save(new Shift(
                    null, ctx.kemang().id(), ctx.cashierKemang().id(), ShiftStatus.CLOSED,
                    kOpening, kExpected, kExpected, 0L, "Closed cleanly", kemangOpen, kemangClose
            ));
            totalShifts++;

            for (Order o : kemangDayOrders) {
                orderRepository.save(withShiftId(o, kShift.id()));
                totalOrders++;
            }
        }

        // 2. Planted Scenario 2: 6 night-shift VOIDED cash transactions at Cabang BSD in last 6 days
        String[] voidReasons = {
                "Customer batal setelah bayar tunai",
                "Salah input modifier ukuran",
                "Double input order kasir malam",
                "Customer ganti metode pembayaran",
                "Item pastry habis saat disiapkan",
                "Kesalahan nominal kembalian"
        };
        for (int i = 1; i <= 6; i++) {
            LocalDate voidDate = todayWib.minusDays(i);
            Instant nightPaid = voidDate.atTime(21, 10 + i * 5).atZone(WIB_ZONE).toInstant();
            Instant nightVoid = voidDate.atTime(21, 18 + i * 5).atZone(WIB_ZONE).toInstant();
            List<OrderItem> items = List.of(
                    lineItem(kopiAren, 2),
                    lineItem(croissant, 1)
            );
            OrderDraft voidDraft = computeOrder(
                    ctx.bsd().id(), bsdShiftByDaysAgo.get(i), ctx.cashierBsd().id(), null,
                    formatOrderNum("BSD", voidDate, orderSeq++),
                    OrderType.TAKE_AWAY, OrderStatus.VOIDED, PaymentMethod.CASH,
                    items, nightPaid, nightPaid, nightVoid, voidReasons[i - 1], ctx.owner().id()
            );
            Order savedVoid = orderRepository.save(voidDraft.order());
            totalOrders++;

            auditLogRepository.save(new AuditLog(
                    null, ctx.bsd().id(), AuditEventType.VOID_TRANSACTION,
                    ctx.cashierBsd().id(), ctx.owner().id(), savedVoid.id().toString(),
                    voidReasons[i - 1],
                    "{\"status\":\"PAID\",\"grandTotal\":" + savedVoid.grandTotal() + "}",
                    "{\"status\":\"VOIDED\",\"voidReason\":\"" + voidReasons[i - 1] + "\"}",
                    nightVoid
            ));

            stockMutationRepository.save(new StockMutation(
                    null, ctx.bsd().id(), kopiAren.id(), ctx.cashierBsd().id(),
                    StockMutationType.VOID_RETURN, 2, 36, 38, kopiAren.costPrice(),
                    savedVoid.id().toString(), "Void return " + savedVoid.orderNumber(), nightVoid
            ));
        }

        // 3. Planted Scenario 1: Active OPEN shift today at Cabang BSD + 2 today paid orders
        // the daily reset runs at 03:00 WIB, so early times move back to stay in the past
        Instant now = Instant.now();
        Instant todayOpen = earlier(todayWib.atTime(8, 0).atZone(WIB_ZONE).toInstant(), now.minus(Duration.ofMinutes(90)));
        Shift openBsdShift = shiftRepository.save(new Shift(
                null, ctx.bsd().id(), ctx.cashierBsd().id(), ShiftStatus.OPEN,
                500_000L, 500_000L, null, null,
                "Active morning shift at Cabang BSD", todayOpen, null
        ));
        totalShifts++;

        long todayCash = 0L;
        for (int i = 0; i < 2; i++) {
            Instant paidAt = earlier(
                    todayWib.atTime(9 + i, 15).atZone(WIB_ZONE).toInstant(),
                    now.minus(Duration.ofMinutes(60 - 40L * i))
            );
            List<OrderItem> items = List.of(lineItem(kopiAren, 1), lineItem(croissant, 1));
            PaymentMethod pm = (i == 0) ? PaymentMethod.CASH : PaymentMethod.QRIS;
            OrderDraft todayDraft = computeOrder(
                    ctx.bsd().id(), openBsdShift.id(), ctx.cashierBsd().id(), null,
                    formatOrderNum("BSD", todayWib, i + 1),
                    OrderType.TAKE_AWAY, OrderStatus.PAID, pm,
                    items, paidAt, paidAt, null, null, null
            );
            Order savedToday = orderRepository.save(todayDraft.order());
            totalOrders++;
            if (pm == PaymentMethod.CASH) {
                todayCash += savedToday.grandTotal();
            } else {
                // seed a verified + duplicate-ignored webhook pair for Webhook Inspector demo
                saveQrisWebhook(savedToday, ctx.bsd().id(), false, paidAt);
                saveQrisWebhook(savedToday, ctx.bsd().id(), true, paidAt.plusSeconds(4));
                saveForgedWebhook(savedToday, ctx.bsd().id(), paidAt.minusSeconds(20));
            }
        }

        shiftRepository.save(new Shift(
                openBsdShift.id(), openBsdShift.branchId(), openBsdShift.cashierId(),
                ShiftStatus.OPEN, openBsdShift.openingCash(), 500_000L + todayCash,
                null, null, openBsdShift.notes(), openBsdShift.openedAt(), null
        ));

        // 4. Seed sample stock mutations & opname audit log for Inventory & Audit views
        Instant opnameAt = todayWib.minusDays(2).atTime(16, 30).atZone(WIB_ZONE).toInstant();
        stockMutationRepository.save(new StockMutation(
                null, ctx.bsd().id(), matcha.id(), ctx.owner().id(),
                StockMutationType.STOCK_IN, 10, 3, 13, matcha.costPrice(),
                "DEMO-RESTOCK-001", "Morning supplier delivery Uji Matcha",
                todayWib.minusDays(4).atTime(9, 0).atZone(WIB_ZONE).toInstant()
        ));
        stockMutationRepository.save(new StockMutation(
                null, ctx.bsd().id(), matcha.id(), ctx.owner().id(),
                StockMutationType.OPNAME_ADJUSTMENT, -2, 5, 3, matcha.costPrice(),
                "DEMO-OPNAME-001", "Stock opname count variance (-2 units)", opnameAt
        ));
        auditLogRepository.save(new AuditLog(
                null, ctx.bsd().id(), AuditEventType.STOCK_OPNAME,
                ctx.owner().id(), ctx.owner().id(), "DEMO-OPNAME-001",
                "Weekly stock opname Cabang BSD",
                "{\"matcha-latte-uji\":5}",
                "{\"matcha-latte-uji\":3,\"financialVariance\":-29000}",
                opnameAt
        ));

        return new HistoryCounts(totalOrders, totalShifts);
    }

    private static Instant earlier(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }

    private void saveForgedWebhook(Order order, UUID branchId, Instant createdAt) {
        UUID idemKey = UUID.nameUUIDFromBytes(("demo-forged-" + order.orderNumber()).getBytes());
        webhookLogRepository.save(new WebhookLog(
                null,
                order.id(),
                branchId,
                idemKey,
                "QRIS_PAYMENT_SETTLED",
                WebhookSignatureStatus.INVALID,
                401,
                false,
                "{\"orderId\":\"" + order.id() + "\",\"idempotencyKey\":\"" + idemKey + "\",\"amount\":" + order.grandTotal() + "}",
                "{\"success\":false,\"code\":\"INVALID_WEBHOOK_SIGNATURE\"}",
                createdAt
        ));
    }

    private void saveQrisWebhook(Order order, UUID branchId, boolean duplicate, Instant createdAt) {
        UUID idemKey = UUID.nameUUIDFromBytes(("demo-qris-" + order.orderNumber() + (duplicate ? "-dup" : "")).getBytes());
        String reqPayload = "{\"orderId\":\"" + order.id() + "\",\"idempotencyKey\":\"" + idemKey + "\",\"amount\":" + order.grandTotal() + ",\"status\":\"PAID\"}";
        String resPayload = duplicate
                ? "{\"status\":\"PAID\",\"duplicate\":true,\"message\":\"Idempotent Duplicate Ignored\"}"
                : "{\"status\":\"PAID\",\"duplicate\":false,\"orderNumber\":\"" + order.orderNumber() + "\"}";

        webhookLogRepository.save(new WebhookLog(
                null,
                order.id(),
                branchId,
                idemKey,
                "QRIS_PAYMENT_SETTLED",
                WebhookSignatureStatus.VERIFIED,
                200,
                duplicate,
                reqPayload,
                resPayload,
                createdAt
        ));
    }

    private List<OrderItem> buildOrderItems(
            Random rng,
            List<Product> catalog,
            Product kopiAren,
            Product croissant,
            Product americano,
            Product nasiGoreng,
            boolean pairCombo
    ) {
        List<OrderItem> items = new ArrayList<>();
        if (pairCombo) {
            items.add(lineItem(kopiAren, 1 + rng.nextInt(2)));
            items.add(lineItem(croissant, 1));
        } else {
            Product first = (rng.nextBoolean() ? americano : nasiGoreng);
            items.add(lineItem(first, 1));
            Product extra = catalog.get(rng.nextInt(catalog.size()));
            if (!extra.id().equals(first.id())) {
                items.add(lineItem(extra, 1));
            }
        }
        return items;
    }

    private OrderItem lineItem(Product product, int qty) {
        long lineTotal = product.sellingPrice() * qty;
        return new OrderItem(
                null, null, product.id(), product.name(), qty,
                product.sellingPrice(), product.costPrice(), 0L, lineTotal, null, List.of()
        );
    }

    private record OrderDraft(Order order) {
    }

    private OrderDraft computeOrder(
            UUID branchId,
            UUID shiftId,
            UUID cashierId,
            UUID tableId,
            String orderNumber,
            OrderType type,
            OrderStatus status,
            PaymentMethod paymentMethod,
            List<OrderItem> items,
            Instant createdAt,
            Instant paidAt,
            Instant voidedAt,
            String voidReason,
            UUID voidApprovedBy
    ) {
        long subtotal = items.stream().mapToLong(OrderItem::lineTotal).sum();
        long serviceCharge = type == OrderType.DINE_IN ? Math.round(subtotal * 0.05d) : 0L;
        long taxAmount = Math.round((subtotal + serviceCharge) * 0.10d);
        long grandTotal = subtotal + serviceCharge + taxAmount;
        long tendered = paymentMethod == PaymentMethod.CASH ? roundUpCash(grandTotal) : grandTotal;
        long change = tendered - grandTotal;

        Order order = new Order(
                null, branchId, shiftId, cashierId, tableId, orderNumber,
                type, status, paymentMethod, subtotal, 0, 0L, subtotal,
                serviceCharge, taxAmount, grandTotal, tendered, change,
                null, voidReason, voidedAt != null ? cashierId : null, voidApprovedBy,
                voidApprovedBy != null, createdAt, createdAt, paidAt, voidedAt, null, items
        );
        return new OrderDraft(order);
    }

    private static long roundUpCash(long amount) {
        long rem = amount % 50_000L;
        return rem == 0 ? amount : amount + (50_000L - rem);
    }

    private static String formatOrderNum(String prefix, LocalDate dateWib, int seq) {
        return String.format("KN-%s-%s-%04d", prefix, ORDER_DATE_FMT.format(dateWib), seq);
    }

    private static Order withShiftId(Order o, UUID shiftId) {
        return new Order(
                o.id(), o.branchId(), shiftId, o.cashierId(), o.tableId(), o.orderNumber(),
                o.orderType(), o.status(), o.paymentMethod(), o.subtotal(), o.discountPercent(),
                o.discountAmount(), o.netSubtotal(), o.serviceCharge(), o.taxAmount(), o.grandTotal(),
                o.amountTendered(), o.changeAmount(), o.discountApprovedBy(), o.voidReason(),
                o.voidedBy(), o.voidApprovedBy(), o.approvedByPin(), o.createdAt(), o.updatedAt(),
                o.paidAt(), o.voidedAt(), o.cancelledAt(), o.items()
        );
    }

    private record ProductSpec(
            String categorySlug,
            String sku,
            String slug,
            String name,
            String description,
            long sellingPrice,
            long costPrice,
            int bsdStock,
            List<ModifierGroup> modifierGroups
    ) {
    }

    private static List<ModifierGroup> drinkModifiers() {
        return List.of(
                new ModifierGroup(null, null, "Size", ModifierSelectionType.SINGLE, true, 1, List.of(
                        new ProductModifier(null, null, "Regular", 0L, true, true, 1),
                        new ProductModifier(null, null, "Large", 6_000L, false, true, 2)
                )),
                new ModifierGroup(null, null, "Ice Level", ModifierSelectionType.SINGLE, true, 2, List.of(
                        new ProductModifier(null, null, "Normal Ice", 0L, true, true, 1),
                        new ProductModifier(null, null, "Less Ice", 0L, false, true, 2)
                )),
                new ModifierGroup(null, null, "Extra Topping", ModifierSelectionType.MULTIPLE, false, 3, List.of(
                        new ProductModifier(null, null, "Extra Espresso Shot", 7_000L, false, true, 1),
                        new ProductModifier(null, null, "Oat Milk Upgrade", 8_000L, false, true, 2)
                ))
        );
    }

    private static List<ModifierGroup> sizeOnlyModifiers() {
        return List.of(
                new ModifierGroup(null, null, "Size", ModifierSelectionType.SINGLE, true, 1, List.of(
                        new ProductModifier(null, null, "Regular", 0L, true, true, 1),
                        new ProductModifier(null, null, "Large", 6_000L, false, true, 2)
                ))
        );
    }

    private static List<ModifierGroup> iceOnlyModifiers() {
        return List.of(
                new ModifierGroup(null, null, "Ice Level", ModifierSelectionType.SINGLE, true, 1, List.of(
                        new ProductModifier(null, null, "Normal Ice", 0L, true, true, 1),
                        new ProductModifier(null, null, "Less Ice", 0L, false, true, 2)
                ))
        );
    }

    private static List<ModifierGroup> warmingModifiers() {
        return List.of(
                new ModifierGroup(null, null, "Serving", ModifierSelectionType.SINGLE, true, 1, List.of(
                        new ProductModifier(null, null, "Warmed", 0L, true, true, 1),
                        new ProductModifier(null, null, "Room Temp", 0L, false, true, 2)
                ))
        );
    }

    private static List<ModifierGroup> spiceModifiers() {
        return List.of(
                new ModifierGroup(null, null, "Spice Level", ModifierSelectionType.SINGLE, true, 1, List.of(
                        new ProductModifier(null, null, "Mild", 0L, true, true, 1),
                        new ProductModifier(null, null, "Spicy", 0L, false, true, 2)
                ))
        );
    }
}
