package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.enums.OrderType;
import com.kopinusa.pos.domain.enums.PaymentMethod;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.domain.model.OrderItem;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.model.Shift;
import com.kopinusa.pos.domain.model.User;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.OrderRepository;
import com.kopinusa.pos.domain.repository.ProductRepository;
import com.kopinusa.pos.domain.repository.ShiftRepository;
import com.kopinusa.pos.domain.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class DashboardAnalyticsAndExportTest {

    private static final ZoneId WIB_ZONE = ZoneId.of("Asia/Jakarta");

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ShiftRepository shiftRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void cashierCannotAccessDashboardOrReportExports() throws Exception {
        String cashierToken = demoLogin("CASHIER");

        mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header("Authorization", "Bearer " + cashierToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/reports/export/excel")
                        .header("Authorization", "Bearer " + cashierToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/reports/export/pdf")
                        .header("Authorization", "Bearer " + cashierToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerDashboardSummaryComputesWibHppProfitNightShiftAnomalyAndExports() throws Exception {
        String ownerToken = demoLogin("OWNER");
        Branch bsd = branchRepository.findByCode("BSD").orElseThrow();
        User cashier = userRepository.findByUsername("cashier_bsd").orElseThrow();
        Shift shift = shiftRepository.findOpenByBranchId(bsd.id()).orElseThrow();
        Product p1 = productRepository.findAllWithModifiers(null, true).get(0);

        // Seed 1 PAID order today WIB with explicit HPP snapshot
        Instant nowWib = Instant.now();
        Order paidOrder = new Order(
                null,
                bsd.id(),
                shift.id(),
                cashier.id(),
                null,
                "ORD-TEST-ANALYTICS-" + UUID.randomUUID().toString().substring(0, 8),
                OrderType.TAKE_AWAY,
                OrderStatus.PAID,
                PaymentMethod.CASH,
                50_000L,
                0,
                0L,
                50_000L,
                0L,
                5_000L,
                55_000L,
                100_000L,
                45_000L,
                null,
                null,
                null,
                null,
                false,
                nowWib,
                nowWib,
                nowWib,
                null,
                null,
                List.of(new OrderItem(
                        null,
                        null,
                        p1.id(),
                        p1.name(),
                        2,
                        25_000L,
                        10_000L,
                        0L,
                        50_000L,
                        null,
                        List.of()
                ))
        );
        orderRepository.save(paidOrder);

        // Seed 3 night-shift (22:00 WIB) VOIDED orders in last 7 days to trigger anomaly signal
        Instant nightWib = LocalDate.now(WIB_ZONE).minusDays(1).atTime(22, 15).atZone(WIB_ZONE).toInstant();
        for (int i = 0; i < 3; i++) {
            orderRepository.save(new Order(
                    null,
                    bsd.id(),
                    shift.id(),
                    cashier.id(),
                    null,
                    "ORD-TEST-VOID-" + i + "-" + UUID.randomUUID().toString().substring(0, 6),
                    OrderType.TAKE_AWAY,
                    OrderStatus.VOIDED,
                    PaymentMethod.CASH,
                    30_000L,
                    0,
                    0L,
                    30_000L,
                    0L,
                    3_000L,
                    33_000L,
                    33_000L,
                    0L,
                    null,
                    "Customer cancelled",
                    cashier.id(),
                    cashier.id(),
                    true,
                    nightWib,
                    nightWib,
                    nightWib,
                    nightWib,
                    null,
                    List.of()
            ));
        }

        // Verify dashboard summary in ALL mode
        MvcResult summaryResult = mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.period.timezone").value("Asia/Jakarta"))
                .andExpect(jsonPath("$.data.period.allBranches").value(true))
                .andExpect(jsonPath("$.data.dailyTrend.length()").value(30))
                .andExpect(jsonPath("$.data.anomalySignal.voidAnomalyDetected").value(true))
                .andExpect(jsonPath("$.data.anomalySignal.severity").value("HIGH"))
                .andReturn();

        JsonNode data = objectMapper.readTree(summaryResult.getResponse().getContentAsString()).get("data");
        long totalRevenue = data.get("kpis").get("totalRevenue").asLong();
        long totalHpp = data.get("kpis").get("totalHpp").asLong();
        long grossProfit = data.get("kpis").get("grossProfit").asLong();
        assertTrue(totalRevenue >= 55_000L);
        assertTrue(totalHpp >= 20_000L);
        assertEquals(totalRevenue - totalHpp, grossProfit);
        assertTrue(data.get("anomalySignal").get("nightShiftVoidCount").asLong() >= 3L);

        // Verify Excel export (.xlsx ZIP signature PK)
        MvcResult excelResult = mockMvc.perform(get("/api/v1/reports/export/excel")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", bsd.id().toString()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andReturn();
        byte[] xlsxBytes = excelResult.getResponse().getContentAsByteArray();
        assertTrue(xlsxBytes.length > 1000);
        assertEquals('P', (char) xlsxBytes[0]);
        assertEquals('K', (char) xlsxBytes[1]);

        // Verify PDF export (%PDF- header)
        MvcResult pdfResult = mockMvc.perform(get("/api/v1/reports/export/pdf")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", "ALL"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn();
        byte[] pdfBytes = pdfResult.getResponse().getContentAsByteArray();
        assertTrue(pdfBytes.length > 1000);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5));
    }

    private String demoLogin(String role) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/demo-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"" + role + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return root.get("data").get("accessToken").asText();
    }
}
