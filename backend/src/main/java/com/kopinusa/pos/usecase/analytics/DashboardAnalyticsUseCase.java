package com.kopinusa.pos.usecase.analytics;

import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator;
import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator.DashboardSummaryData;
import com.kopinusa.pos.domain.exception.BusinessRuleException;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.BranchStock;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.BranchStockRepository;
import com.kopinusa.pos.domain.repository.OrderRepository;
import com.kopinusa.pos.domain.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class DashboardAnalyticsUseCase {

    public static final ZoneId WIB_ZONE = ProfitAnalyticsCalculator.WIB_ZONE;
    private static final int DEFAULT_DAYS = 30;
    private static final int MAX_DAYS = 90;

    private final OrderRepository orderRepository;
    private final BranchRepository branchRepository;
    private final ProductRepository productRepository;
    private final BranchStockRepository branchStockRepository;

    public DashboardAnalyticsUseCase(
            OrderRepository orderRepository,
            BranchRepository branchRepository,
            ProductRepository productRepository,
            BranchStockRepository branchStockRepository
    ) {
        this.orderRepository = orderRepository;
        this.branchRepository = branchRepository;
        this.productRepository = productRepository;
        this.branchStockRepository = branchStockRepository;
    }

    public record ReportBundle(
            DashboardSummaryData summary,
            List<Order> paidOrders,
            Map<UUID, String> branchNamesById
    ) {
    }

    public DashboardSummaryData getSummary(UUID branchId, LocalDate fromDate, LocalDate toDate, Integer days) {
        return loadBundle(branchId, fromDate, toDate, days).summary();
    }

    public ReportBundle loadBundle(UUID branchId, LocalDate fromDate, LocalDate toDate, Integer days) {
        LocalDate todayWib = LocalDate.now(WIB_ZONE);
        int resolvedDays = days == null ? DEFAULT_DAYS : Math.max(1, Math.min(days, MAX_DAYS));

        LocalDate resolvedTo = toDate != null ? toDate : todayWib;
        LocalDate resolvedFrom = fromDate != null ? fromDate : resolvedTo.minusDays(resolvedDays - 1L);

        if (resolvedFrom.isAfter(resolvedTo)) {
            throw new BusinessRuleException("INVALID_DATE_RANGE", "fromDate must not be after toDate");
        }
        if (resolvedTo.toEpochDay() - resolvedFrom.toEpochDay() >= MAX_DAYS) {
            throw new BusinessRuleException("DATE_RANGE_TOO_LARGE", "Date range must not exceed 90 days");
        }

        Instant fromInstant = resolvedFrom.atStartOfDay(WIB_ZONE).toInstant();
        Instant toInstant = resolvedTo.plusDays(1).atStartOfDay(WIB_ZONE).minusNanos(1).toInstant();
        Instant sevenDaysAgoInstant = todayWib.minusDays(6).atStartOfDay(WIB_ZONE).toInstant();

        List<Order> paidOrders = orderRepository.findPaidOrdersBetween(branchId, fromInstant, toInstant);
        List<Order> voidedOrders7d = orderRepository.findVoidedOrdersSince(branchId, sevenDaysAgoInstant);
        List<Branch> branches = branchRepository.findAllActive();
        List<Product> products = productRepository.findAllWithModifiers(null, false);
        List<BranchStock> branchStocks = branchId != null
                ? branchStockRepository.findAllByBranchId(branchId)
                : branchStockRepository.findAll();

        DashboardSummaryData summary = ProfitAnalyticsCalculator.computeSummary(
                resolvedFrom,
                resolvedTo,
                branchId,
                paidOrders,
                voidedOrders7d,
                branches,
                products,
                branchStocks
        );

        Map<UUID, String> branchNames = branches.stream()
                .collect(Collectors.toMap(Branch::id, Branch::name, (a, b) -> a));

        return new ReportBundle(summary, paidOrders, branchNames);
    }
}
