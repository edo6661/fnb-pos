package com.kopinusa.pos.domain.calculator;

import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.BranchStock;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.domain.model.OrderItem;
import com.kopinusa.pos.domain.model.Product;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ProfitAnalyticsCalculator {

    public static final ZoneId WIB_ZONE = ZoneId.of("Asia/Jakarta");

    private ProfitAnalyticsCalculator() {
    }

    public record DashboardSummaryData(
            LocalDate fromDate,
            LocalDate toDate,
            int days,
            boolean allBranches,
            UUID branchId,
            String branchName,
            KpiMetrics kpis,
            List<DailyProfitPoint> dailyTrend,
            List<BranchBreakdown> branchBreakdown,
            List<MenuPerformance> topItems,
            List<MenuPerformance> slowItems,
            AnomalySignal anomalySignal
    ) {
    }

    public record KpiMetrics(
            long totalRevenue,
            long netSales,
            long totalHpp,
            long grossProfit,
            double grossMarginPercent,
            long totalTransactions,
            long averageOrderValue,
            long totalServiceCharge,
            long totalTaxAmount
    ) {
    }

    public record DailyProfitPoint(
            LocalDate date,
            long revenue,
            long hpp,
            long grossProfit,
            long transactions
    ) {
    }

    public record BranchBreakdown(
            UUID branchId,
            String branchCode,
            String branchName,
            long revenue,
            long hpp,
            long grossProfit,
            double grossMarginPercent,
            long transactions
    ) {
    }

    public record MenuPerformance(
            UUID productId,
            String sku,
            String productName,
            long qtySold,
            long revenue,
            long hpp,
            long grossProfit,
            double marginPercent
    ) {
    }

    public record AnomalySignal(
            boolean hasAnomaly,
            String severity,
            boolean voidAnomalyDetected,
            long nightShiftVoidCount,
            long totalVoidCount7d,
            long voidedAmount7d,
            UUID topVoidBranchId,
            String topVoidBranchName,
            long lowStockCount,
            long outOfStockCount,
            String suggestedAiPrompt
    ) {
    }

    public static long computeOrderHpp(Order order) {
        if (order.items() == null || order.items().isEmpty()) {
            return 0L;
        }
        long sum = 0L;
        for (OrderItem item : order.items()) {
            sum += (long) item.qty() * item.unitCostPrice();
        }
        return sum;
    }

    public static double computeMarginPercent(long revenue, long grossProfit) {
        if (revenue <= 0L) {
            return 0.0;
        }
        return Math.round((grossProfit * 1000.0) / revenue) / 10.0;
    }

    public static boolean isNightShiftWib(Instant timestamp) {
        if (timestamp == null) {
            return false;
        }
        int hour = timestamp.atZone(WIB_ZONE).getHour();
        return hour >= 17 || hour < 5;
    }

    public static LocalDate toWibDate(Instant timestamp) {
        return timestamp.atZone(WIB_ZONE).toLocalDate();
    }

    public static DashboardSummaryData computeSummary(
            LocalDate fromDate,
            LocalDate toDate,
            UUID scopedBranchId,
            List<Order> paidOrders,
            List<Order> voidedOrders7d,
            List<Branch> branches,
            List<Product> products,
            List<BranchStock> branchStocks
    ) {
        Map<UUID, Branch> branchMap = new LinkedHashMap<>();
        for (Branch branch : branches) {
            branchMap.put(branch.id(), branch);
        }

        boolean allBranches = scopedBranchId == null;
        String branchName = allBranches
                ? "Semua Cabang"
                : branchMap.containsKey(scopedBranchId) ? branchMap.get(scopedBranchId).name() : "Unknown";

        // pre-fill every WIB calendar date so zero-revenue days appear cleanly in trend charts
        Map<LocalDate, DailyMutable> dailyMap = new LinkedHashMap<>();
        for (LocalDate d = fromDate; !d.isAfter(toDate); d = d.plusDays(1)) {
            dailyMap.put(d, new DailyMutable());
        }

        Map<UUID, BranchMutable> branchAgg = new LinkedHashMap<>();
        for (Branch b : branches) {
            if (scopedBranchId == null || b.id().equals(scopedBranchId)) {
                branchAgg.put(b.id(), new BranchMutable(b));
            }
        }

        Map<UUID, Product> productMap = new HashMap<>();
        Map<UUID, ProductMutable> productAgg = new HashMap<>();
        for (Product p : products) {
            productMap.put(p.id(), p);
            if (p.active()) {
                productAgg.put(p.id(), new ProductMutable(p.id(), p.sku(), p.name()));
            }
        }

        long totalRevenue = 0L;
        long netSales = 0L;
        long totalHpp = 0L;
        long totalServiceCharge = 0L;
        long totalTaxAmount = 0L;
        long totalTransactions = 0L;

        for (Order order : paidOrders) {
            long orderHpp = computeOrderHpp(order);
            long orderRevenue = order.grandTotal();

            totalRevenue += orderRevenue;
            netSales += order.netSubtotal();
            totalHpp += orderHpp;
            totalServiceCharge += order.serviceCharge();
            totalTaxAmount += order.taxAmount();
            totalTransactions += 1L;

            Instant effectivePaidAt = order.paidAt() != null ? order.paidAt() : order.createdAt();
            if (effectivePaidAt != null) {
                LocalDate wibDate = toWibDate(effectivePaidAt);
                DailyMutable dayBucket = dailyMap.get(wibDate);
                if (dayBucket != null) {
                    dayBucket.revenue += orderRevenue;
                    dayBucket.hpp += orderHpp;
                    dayBucket.transactions += 1L;
                }
            }

            BranchMutable branchBucket = branchAgg.get(order.branchId());
            if (branchBucket != null) {
                branchBucket.revenue += orderRevenue;
                branchBucket.hpp += orderHpp;
                branchBucket.transactions += 1L;
            }

            if (order.items() != null) {
                for (OrderItem item : order.items()) {
                    ProductMutable pm = productAgg.computeIfAbsent(
                            item.productId(),
                            id -> {
                                Product known = productMap.get(id);
                                return new ProductMutable(
                                        id,
                                        known != null ? known.sku() : "-",
                                        item.productNameSnapshot()
                                );
                            }
                    );
                    pm.qtySold += item.qty();
                    pm.revenue += item.lineTotal();
                    pm.hpp += (long) item.qty() * item.unitCostPrice();
                }
            }
        }

        long grossProfit = totalRevenue - totalHpp;
        double grossMarginPercent = computeMarginPercent(totalRevenue, grossProfit);
        long averageOrderValue = totalTransactions > 0L
                ? Math.round((double) totalRevenue / totalTransactions)
                : 0L;

        KpiMetrics kpis = new KpiMetrics(
                totalRevenue,
                netSales,
                totalHpp,
                grossProfit,
                grossMarginPercent,
                totalTransactions,
                averageOrderValue,
                totalServiceCharge,
                totalTaxAmount
        );

        List<DailyProfitPoint> dailyTrend = new ArrayList<>(dailyMap.size());
        for (Map.Entry<LocalDate, DailyMutable> entry : dailyMap.entrySet()) {
            DailyMutable dm = entry.getValue();
            dailyTrend.add(new DailyProfitPoint(
                    entry.getKey(),
                    dm.revenue,
                    dm.hpp,
                    dm.revenue - dm.hpp,
                    dm.transactions
            ));
        }

        List<BranchBreakdown> branchBreakdown = branchAgg.values().stream()
                .map(bm -> {
                    long gp = bm.revenue - bm.hpp;
                    return new BranchBreakdown(
                            bm.branch.id(),
                            bm.branch.code(),
                            bm.branch.name(),
                            bm.revenue,
                            bm.hpp,
                            gp,
                            computeMarginPercent(bm.revenue, gp),
                            bm.transactions
                    );
                })
                .sorted(Comparator.comparingLong(BranchBreakdown::revenue).reversed())
                .toList();

        List<MenuPerformance> allMenuPerf = productAgg.values().stream()
                .map(pm -> {
                    long gp = pm.revenue - pm.hpp;
                    return new MenuPerformance(
                            pm.productId,
                            pm.sku,
                            pm.productName,
                            pm.qtySold,
                            pm.revenue,
                            pm.hpp,
                            gp,
                            computeMarginPercent(pm.revenue, gp)
                    );
                })
                .toList();

        List<MenuPerformance> topItems = allMenuPerf.stream()
                .filter(m -> m.qtySold() > 0)
                .sorted(Comparator.comparingLong(MenuPerformance::qtySold).reversed()
                        .thenComparing(Comparator.comparingLong(MenuPerformance::revenue).reversed()))
                .limit(5)
                .toList();

        List<MenuPerformance> slowItems = allMenuPerf.stream()
                .sorted(Comparator.comparingLong(MenuPerformance::qtySold)
                        .thenComparingLong(MenuPerformance::revenue))
                .limit(5)
                .toList();

        AnomalySignal anomalySignal = computeAnomalySignal(
                scopedBranchId,
                voidedOrders7d,
                branchMap,
                productMap,
                branchStocks
        );

        int days = (int) (toDate.toEpochDay() - fromDate.toEpochDay()) + 1;
        return new DashboardSummaryData(
                fromDate,
                toDate,
                days,
                allBranches,
                scopedBranchId,
                branchName,
                kpis,
                dailyTrend,
                branchBreakdown,
                topItems,
                slowItems,
                anomalySignal
        );
    }

    private static AnomalySignal computeAnomalySignal(
            UUID scopedBranchId,
            List<Order> voidedOrders7d,
            Map<UUID, Branch> branchMap,
            Map<UUID, Product> productMap,
            List<BranchStock> branchStocks
    ) {
        long totalVoidCount7d = 0L;
        long nightShiftVoidCount = 0L;
        long voidedAmount7d = 0L;
        Map<UUID, Long> nightVoidsByBranch = new HashMap<>();

        for (Order v : voidedOrders7d) {
            totalVoidCount7d += 1L;
            voidedAmount7d += v.grandTotal();
            Instant voidTs = v.voidedAt() != null ? v.voidedAt() : v.createdAt();
            if (isNightShiftWib(voidTs)) {
                nightShiftVoidCount += 1L;
                nightVoidsByBranch.merge(v.branchId(), 1L, Long::sum);
            }
        }

        UUID topVoidBranchId = null;
        long topBranchNightVoids = 0L;
        for (Map.Entry<UUID, Long> entry : nightVoidsByBranch.entrySet()) {
            if (entry.getValue() > topBranchNightVoids) {
                topBranchNightVoids = entry.getValue();
                topVoidBranchId = entry.getKey();
            }
        }
        String topVoidBranchName = topVoidBranchId != null && branchMap.containsKey(topVoidBranchId)
                ? branchMap.get(topVoidBranchId).name()
                : null;

        boolean voidAnomalyDetected = nightShiftVoidCount >= 3L || totalVoidCount7d >= 5L;

        long lowStockCount = 0L;
        long outOfStockCount = 0L;
        for (BranchStock bs : branchStocks) {
            if (scopedBranchId != null && !bs.branchId().equals(scopedBranchId)) {
                continue;
            }
            Product product = productMap.get(bs.productId());
            if (product == null || !product.active()) {
                continue;
            }
            if (bs.stockQty() <= 0) {
                outOfStockCount += 1L;
                lowStockCount += 1L;
            } else if (bs.stockQty() <= product.lowStockThreshold()) {
                lowStockCount += 1L;
            }
        }

        boolean hasAnomaly = voidAnomalyDetected || lowStockCount > 0L;
        String severity = voidAnomalyDetected ? "HIGH" : (lowStockCount > 0L ? "MEDIUM" : "NONE");
        String suggestedPrompt = voidAnomalyDetected
                ? "Investigasi lonjakan void pada shift malam 7 hari terakhir"
                : (lowStockCount > 0L ? "Produk mana saja yang stoknya menipis dan perlu restock segera?" : null);

        return new AnomalySignal(
                hasAnomaly,
                severity,
                voidAnomalyDetected,
                nightShiftVoidCount,
                totalVoidCount7d,
                voidedAmount7d,
                topVoidBranchId,
                topVoidBranchName,
                lowStockCount,
                outOfStockCount,
                suggestedPrompt
        );
    }

    private static final class DailyMutable {
        long revenue;
        long hpp;
        long transactions;
    }

    private static final class BranchMutable {
        final Branch branch;
        long revenue;
        long hpp;
        long transactions;

        BranchMutable(Branch branch) {
            this.branch = branch;
        }
    }

    private static final class ProductMutable {
        final UUID productId;
        final String sku;
        final String productName;
        long qtySold;
        long revenue;
        long hpp;

        ProductMutable(UUID productId, String sku, String productName) {
            this.productId = productId;
            this.sku = sku;
            this.productName = productName;
        }
    }
}
