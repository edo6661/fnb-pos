package com.kopinusa.pos.usecase.seed;

import com.kopinusa.pos.domain.enums.ModifierSelectionType;
import com.kopinusa.pos.domain.enums.ShiftStatus;
import com.kopinusa.pos.domain.enums.TableStatus;
import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.Category;
import com.kopinusa.pos.domain.model.DiningTable;
import com.kopinusa.pos.domain.model.ModifierGroup;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.model.ProductModifier;
import com.kopinusa.pos.domain.model.Shift;
import com.kopinusa.pos.domain.model.User;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.BranchStockRepository;
import com.kopinusa.pos.domain.repository.CategoryRepository;
import com.kopinusa.pos.domain.repository.DiningTableRepository;
import com.kopinusa.pos.domain.repository.ProductRepository;
import com.kopinusa.pos.domain.repository.ShiftRepository;
import com.kopinusa.pos.domain.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class BootstrapSeedRunner implements ApplicationRunner {

    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final BranchStockRepository branchStockRepository;
    private final DiningTableRepository diningTableRepository;
    private final ShiftRepository shiftRepository;
    private final PasswordEncoder passwordEncoder;
    private final String supervisorDemoPin;

    public BootstrapSeedRunner(
            BranchRepository branchRepository,
            UserRepository userRepository,
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            BranchStockRepository branchStockRepository,
            DiningTableRepository diningTableRepository,
            ShiftRepository shiftRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.security.supervisor-demo-pin:1234}") String supervisorDemoPin
    ) {
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.branchStockRepository = branchStockRepository;
        this.diningTableRepository = diningTableRepository;
        this.shiftRepository = shiftRepository;
        this.passwordEncoder = passwordEncoder;
        this.supervisorDemoPin = supervisorDemoPin;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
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

        if (categoryRepository.count() == 0) {
            Category coffee = categoryRepository.save(new Category(null, "coffee", "Coffee", 1, true, null, null));
            Category nonCoffee = categoryRepository.save(new Category(null, "non-coffee", "Non-Coffee", 2, true, null, null));
            Category pastry = categoryRepository.save(new Category(null, "pastry", "Pastry", 3, true, null, null));
            categoryRepository.save(new Category(null, "main-course", "Main Course", 4, true, null, null));

            if (productRepository.count() == 0) {
                List<Product> seededProducts = List.of(
                        productRepository.save(new Product(
                                null, coffee.id(), "KN-COF-001", "kopi-susu-gula-aren",
                                "Kopi Susu Gula Aren", "House signature espresso with organic palm sugar and fresh milk",
                                28000L, 11000L, 5, null, 0, true, null, null,
                                List.of(
                                        new ModifierGroup(null, null, "Size", ModifierSelectionType.SINGLE, true, 1, List.of(
                                                new ProductModifier(null, null, "Regular", 0L, true, true, 1),
                                                new ProductModifier(null, null, "Large", 6000L, false, true, 2)
                                        )),
                                        new ModifierGroup(null, null, "Ice Level", ModifierSelectionType.SINGLE, true, 2, List.of(
                                                new ProductModifier(null, null, "Normal Ice", 0L, true, true, 1),
                                                new ProductModifier(null, null, "Less Ice", 0L, false, true, 2)
                                        ))
                                )
                        )),
                        productRepository.save(new Product(
                                null, coffee.id(), "KN-COF-002", "americano-arabika",
                                "Americano Arabika", "Double ristretto arabica single origin",
                                24000L, 8500L, 5, null, 0, true, null, null, List.of()
                        )),
                        productRepository.save(new Product(
                                null, pastry.id(), "KN-PAS-001", "butter-croissant",
                                "Butter Croissant", "Flaky French-butter laminated croissant baked fresh daily",
                                26000L, 12000L, 5, null, 0, true, null, null, List.of()
                        )),
                        productRepository.save(new Product(
                                null, nonCoffee.id(), "KN-NCF-001", "matcha-latte-uji",
                                "Matcha Latte Uji", "Ceremonial Uji matcha whisked with steamed milk",
                                34000L, 14500L, 5, null, 0, true, null, null, List.of()
                        ))
                );

                for (Branch branch : List.of(bsd, kemang)) {
                    for (Product product : seededProducts) {
                        branchStockRepository.ensureStockRow(branch.id(), product.id(), 25);
                    }
                }
            }
        }

        if (diningTableRepository.count() == 0) {
            for (Branch branch : List.of(bsd, kemang)) {
                for (int i = 1; i <= 12; i++) {
                    String code = String.format("T%02d", i);
                    String name = String.format("Meja %02d", i);
                    diningTableRepository.save(new DiningTable(
                            null, branch.id(), code, name, 4, TableStatus.AVAILABLE, null, true, null, null
                    ));
                }
            }
        }

        if (shiftRepository.count() == 0) {
            userRepository.findByUsername("cashier_bsd").ifPresent(cashierBsd -> {
                if (shiftRepository.findOpenByBranchId(bsd.id()).isEmpty()) {
                    shiftRepository.save(new Shift(
                            null,
                            bsd.id(),
                            cashierBsd.id(),
                            ShiftStatus.OPEN,
                            500_000L,
                            500_000L,
                            null,
                            null,
                            "Pre-seeded active shift for Cabang BSD",
                            null,
                            null
                    ));
                }
            });
        }
    }
}
