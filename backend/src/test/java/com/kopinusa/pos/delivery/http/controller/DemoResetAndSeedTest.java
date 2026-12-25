package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.domain.enums.ShiftStatus;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.model.Shift;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.OrderRepository;
import com.kopinusa.pos.domain.repository.ProductRepository;
import com.kopinusa.pos.domain.repository.ShiftRepository;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class DemoResetAndSeedTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ShiftRepository shiftRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void demoResetIsIdempotentAndPopulatesAllFivePlantedScenarios() throws Exception {
        String ownerToken = demoLogin("OWNER");

        // Run reset twice consecutively to verify idempotency and 0 duplicate errors
        for (int attempt = 0; attempt < 2; attempt++) {
            mockMvc.perform(post("/api/v1/demo/reset")
                            .header("Authorization", "Bearer " + ownerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.products").value(18))
                    .andExpect(jsonPath("$.data.timezone").value("Asia/Jakarta"));
        }

        Branch bsd = branchRepository.findByCode("BSD").orElseThrow();

        // Scenario 1: Active OPEN shift at Cabang BSD
        assertTrue(shiftRepository.findOpenByBranchId(bsd.id()).isPresent());

        // the reset runs before opening hours, and nothing seeded may lie in the future
        assertTrue(orderRepository.findOrdersFiltered(null, null, null, Instant.now(), null, null).isEmpty());

        // Scenario 4: Yesterday's closed shift with -Rp 50.000 shortage
        List<Shift> bsdShifts = shiftRepository.findAllOrdered(bsd.id());
        assertTrue(bsdShifts.stream().anyMatch(s ->
                s.status() == ShiftStatus.CLOSED && Long.valueOf(-50_000L).equals(s.variance())
        ));

        // Scenario 2 & 3: Night-shift void anomaly (>= 6) & low-stock items (<= 3)
        MvcResult summaryRes = mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", bsd.id().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.anomalySignal.voidAnomalyDetected").value(true))
                .andReturn();

        JsonNode anomaly = objectMapper.readTree(summaryRes.getResponse().getContentAsString())
                .get("data").get("anomalySignal");
        assertTrue(anomaly.get("nightShiftVoidCount").asInt() >= 6);
        assertTrue(anomaly.get("lowStockCount").asInt() >= 3);

        // Scenario 5: Co-occurrence cross-sell for Kopi Susu Gula Aren -> Butter Croissant
        Product kopiAren = productRepository.findAllWithModifiers(null, true).stream()
                .filter(p -> "kopi-susu-gula-aren".equals(p.slug()))
                .findFirst()
                .orElseThrow();

        MvcResult crossSellRes = mockMvc.perform(get("/api/v1/pos/cross-sell")
                        .param("productIds", kopiAren.id().toString())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", bsd.id().toString()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode suggestions = objectMapper.readTree(crossSellRes.getResponse().getContentAsString()).get("data");
        assertTrue(suggestions.isArray() && suggestions.size() > 0);
        assertEquals("KN-PAS-001", suggestions.get(0).get("sku").asText());
    }

    private String demoLogin(String role) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/demo-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"" + role + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }
}
