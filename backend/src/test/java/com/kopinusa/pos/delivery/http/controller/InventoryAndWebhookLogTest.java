package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.domain.enums.StockMutationType;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.BranchStockRepository;
import com.kopinusa.pos.domain.repository.ProductRepository;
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

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class InventoryAndWebhookLogTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private BranchStockRepository branchStockRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void restockAndOpnameCalculateFinancialVarianceAndWriteImmutableLedgers() throws Exception {
        String ownerToken = demoLogin("OWNER");
        Branch kemang = branchRepository.findByCode("KEMANG").orElseThrow();
        List<Product> products = productRepository.findAllWithModifiers(null, true);
        Product p1 = products.get(0);
        Product p2 = products.get(1);

        int initialP1 = branchStockRepository.findStockQty(kemang.id(), p1.id()).orElse(0);

        // 1. Restock p1 by +10
        String restockBody = """
                {
                  "productId": "%s",
                  "qty": 10,
                  "notes": "Morning supplier delivery"
                }
                """.formatted(p1.id());

        mockMvc.perform(post("/api/v1/inventory/restock")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", kemang.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restockBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.type").value("STOCK_IN"))
                .andExpect(jsonPath("$.data.qtyChange").value(10))
                .andExpect(jsonPath("$.data.stockBefore").value(initialP1))
                .andExpect(jsonPath("$.data.stockAfter").value(initialP1 + 10));

        int afterRestockP1 = branchStockRepository.findStockQty(kemang.id(), p1.id()).orElseThrow();
        assertEquals(initialP1 + 10, afterRestockP1);

        // 2. Stock Opname: p1 loses 3 units (shrinkage), p2 gains 2 units
        int sysP1 = afterRestockP1;
        int physP1 = Math.max(0, sysP1 - 3);
        int varP1 = physP1 - sysP1;

        int sysP2 = branchStockRepository.findStockQty(kemang.id(), p2.id()).orElse(0);
        int physP2 = sysP2 + 2;
        int varP2 = 2;

        long expectedFinancialVariance = (long) varP1 * p1.costPrice() + (long) varP2 * p2.costPrice();

        String opnameBody = """
                {
                  "notes": "Weekly cycle count",
                  "items": [
                    { "productId": "%s", "physicalStock": %d, "notes": "Spillage" },
                    { "productId": "%s", "physicalStock": %d, "notes": "Found extra box" }
                  ]
                }
                """.formatted(p1.id(), physP1, p2.id(), physP2);

        MvcResult opnameResult = mockMvc.perform(post("/api/v1/inventory/opname")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", kemang.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(opnameBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalFinancialVariance").value(expectedFinancialVariance))
                .andExpect(jsonPath("$.data.adjustedItemCount").value(2))
                .andExpect(jsonPath("$.data.items[0].variance").value(varP1))
                .andExpect(jsonPath("$.data.items[0].financialVariance").value((long) varP1 * p1.costPrice()))
                .andExpect(jsonPath("$.data.items[1].variance").value(varP2))
                .andExpect(jsonPath("$.data.items[1].financialVariance").value((long) varP2 * p2.costPrice()))
                .andReturn();

        String opnameRef = objectMapper.readTree(opnameResult.getResponse().getContentAsString())
                .path("data").path("referenceId").asText();

        assertEquals(physP1, branchStockRepository.findStockQty(kemang.id(), p1.id()).orElseThrow());
        assertEquals(physP2, branchStockRepository.findStockQty(kemang.id(), p2.id()).orElseThrow());

        // Verify OPNAME_ADJUSTMENT rows in stock_mutations
        MvcResult mutationsRes = mockMvc.perform(get("/api/v1/inventory/mutations")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", kemang.id().toString())
                        .param("type", StockMutationType.OPNAME_ADJUSTMENT.name()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode mutationsData = objectMapper.readTree(mutationsRes.getResponse().getContentAsString()).path("data");
        boolean foundOpnameMutation = false;
        for (JsonNode row : mutationsData) {
            if (opnameRef.equals(row.path("referenceId").asText())) {
                foundOpnameMutation = true;
                break;
            }
        }
        assertTrue(foundOpnameMutation, "Expected OPNAME_ADJUSTMENT mutation with opname referenceId");

        // Verify STOCK_OPNAME audit log entry
        MvcResult auditRes = mockMvc.perform(get("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", kemang.id().toString())
                        .param("eventType", AuditEventType.STOCK_OPNAME.name()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode auditData = objectMapper.readTree(auditRes.getResponse().getContentAsString()).path("data");
        boolean foundAudit = false;
        for (JsonNode row : auditData) {
            if (opnameRef.equals(row.path("referenceId").asText())) {
                foundAudit = true;
                assertTrue(row.path("beforeState").asText().contains(p1.sku()));
                assertTrue(row.path("afterState").asText().contains("totalFinancialVariance"));
                break;
            }
        }
        assertTrue(foundAudit, "Expected STOCK_OPNAME entry in audit_logs");
    }

    @Test
    void semuaCabangBlocksOperationalMutationsAndCashierIsForbidden() throws Exception {
        String ownerToken = demoLogin("OWNER");
        String cashierToken = demoLogin("CASHIER");
        Product p1 = productRepository.findAllWithModifiers(null, true).getFirst();

        // Owner with X-Branch-Id: ALL -> 422 BRANCH_SELECTION_REQUIRED on restock & opname
        String restockBody = """
                { "productId": "%s", "qty": 5 }
                """.formatted(p1.id());

        mockMvc.perform(post("/api/v1/inventory/restock")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", "ALL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restockBody))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.code").value("BRANCH_SELECTION_REQUIRED"));

        String opnameBody = """
                { "items": [ { "productId": "%s", "physicalStock": 10 } ] }
                """.formatted(p1.id());

        mockMvc.perform(post("/api/v1/inventory/opname")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", "ALL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(opnameBody))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.code").value("BRANCH_SELECTION_REQUIRED"));

        // Cashier -> 403 FORBIDDEN on inventory & webhook-logs
        mockMvc.perform(get("/api/v1/inventory/stocks")
                        .header("Authorization", "Bearer " + cashierToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/webhook-logs")
                        .header("Authorization", "Bearer " + cashierToken))
                .andExpect(status().isForbidden());

        // Owner monitoring on ALL -> 200 OK for stocks and paginated webhook-logs
        mockMvc.perform(get("/api/v1/inventory/stocks")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());

        mockMvc.perform(get("/api/v1/webhook-logs")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", "ALL")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(10))
                .andExpect(jsonPath("$.data.content").isArray());
    }

    private String demoLogin(String role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/demo-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"" + role + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }
}
