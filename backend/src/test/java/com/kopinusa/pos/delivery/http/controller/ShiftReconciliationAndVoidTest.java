package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.domain.enums.ShiftStatus;
import com.kopinusa.pos.domain.enums.TableStatus;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.DiningTable;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.model.Shift;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.BranchStockRepository;
import com.kopinusa.pos.domain.repository.DiningTableRepository;
import com.kopinusa.pos.domain.repository.ProductRepository;
import com.kopinusa.pos.domain.repository.ShiftRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
class ShiftReconciliationAndVoidTest {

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

    @Autowired
    private DiningTableRepository diningTableRepository;

    @Autowired
    private ShiftRepository shiftRepository;

    @Value("${app.qris.webhook-secret}")
    private String qrisWebhookSecret;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void shiftCloseBlockedByOpenBillAndVarianceWritesAuditLog() throws Exception {
        String cashierToken = demoLogin("CASHIER");
        String ownerToken = demoLogin("OWNER");
        Branch kemang = branchRepository.findByCode("KEMANG").orElseThrow();
        Product product = productRepository.findAllWithModifiers(null, true).getFirst();
        DiningTable table = diningTableRepository.findByBranchIdOrdered(kemang.id(), true).stream()
                .filter(t -> t.status() == TableStatus.AVAILABLE)
                .findFirst()
                .orElseThrow();

        // ensure an open shift on Kemang as Owner
        Shift shift = ensureOpenShift(ownerToken, kemang.id(), 300_000L);

        // create an OPEN_BILL dine-in order on Kemang
        String createOrderJson = """
                {
                  "orderType": "DINE_IN",
                  "tableId": "%s",
                  "items": [{ "productId": "%s", "qty": 1, "modifierIds": [] }]
                }
                """.formatted(table.id(), product.id());

        MvcResult openBillResult = mockMvc.perform(post("/api/v1/pos/orders")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", kemang.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createOrderJson))
                .andExpect(status().isCreated())
                .andReturn();
        UUID openOrderId = UUID.fromString(
                objectMapper.readTree(openBillResult.getResponse().getContentAsString()).path("data").path("id").asText()
        );

        // attempt to close shift while OPEN_BILL exists -> 409 CONFLICT
        String closeJson = """
                {
                  "actualCash": 295000,
                  "notes": "Shortage test"
                }
                """;
        mockMvc.perform(post("/api/v1/shifts/" + shift.id() + "/close")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", kemang.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(closeJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("OPEN_BILLS_EXIST"))
                .andExpect(jsonPath("$.error.details.occupiedTables").isArray())
                .andExpect(jsonPath("$.error.details.occupiedTables[0].tableName").value(table.name()));

        // cancel the open bill, then close shift with 5000 shortage
        mockMvc.perform(post("/api/v1/pos/orders/" + openOrderId + "/cancel")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", kemang.id().toString()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/shifts/" + shift.id() + "/close")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", kemang.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(closeJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"))
                .andExpect(jsonPath("$.data.variance").value(-5000));

        // cashier cannot access audit-logs
        mockMvc.perform(get("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + cashierToken))
                .andExpect(status().isForbidden());

        // owner sees SHIFT_VARIANCE audit log
        MvcResult auditResult = mockMvc.perform(get("/api/v1/audit-logs")
                        .param("eventType", AuditEventType.SHIFT_VARIANCE.name())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", kemang.id().toString()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode auditData = objectMapper.readTree(auditResult.getResponse().getContentAsString()).path("data");
        assertTrue(auditData.isArray() && !auditData.isEmpty());
        assertEquals(shift.id().toString(), auditData.get(0).path("referenceId").asText());
    }

    @Test
    void atomicVoidRestoresStockAndAdjustsCashOnlyShiftExpectedCash() throws Exception {
        String cashierToken = demoLogin("CASHIER");
        String ownerToken = demoLogin("OWNER");
        Branch bsd = branchRepository.findByCode("BSD").orElseThrow();
        Product product = productRepository.findAllWithModifiers(null, true).getFirst();
        Shift shift = ensureOpenShift(cashierToken, bsd.id(), 500_000L);

        int initialStock = branchStockRepository.findStockQty(bsd.id(), product.id()).orElseThrow();
        long initialExpectedCash = shift.expectedCash();

        // 1. Create & pay CASH order
        String cashOrderJson = """
                {
                  "orderType": "TAKE_AWAY",
                  "paymentMethod": "CASH",
                  "amountTendered": 100000,
                  "items": [{ "productId": "%s", "qty": 2, "modifierIds": [] }]
                }
                """.formatted(product.id());
        MvcResult cashRes = mockMvc.perform(post("/api/v1/pos/orders")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cashOrderJson))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode cashData = objectMapper.readTree(cashRes.getResponse().getContentAsString()).path("data");
        UUID cashOrderId = UUID.fromString(cashData.path("id").asText());
        long cashGrandTotal = cashData.path("grandTotal").asLong();

        // 2. Create & pay QRIS order
        String qrisDraftJson = """
                {
                  "orderType": "TAKE_AWAY",
                  "items": [{ "productId": "%s", "qty": 1, "modifierIds": [] }]
                }
                """.formatted(product.id());
        MvcResult qrisDraftRes = mockMvc.perform(post("/api/v1/pos/orders")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(qrisDraftJson))
                .andExpect(status().isCreated())
                .andReturn();
        UUID qrisOrderId = UUID.fromString(
                objectMapper.readTree(qrisDraftRes.getResponse().getContentAsString()).path("data").path("id").asText()
        );
        MvcResult qrisInitRes = mockMvc.perform(post("/api/v1/pos/orders/" + qrisOrderId + "/qris")
                        .header("Authorization", "Bearer " + cashierToken))
                .andExpect(status().isOk())
                .andReturn();
        String idempotencyKey = objectMapper.readTree(qrisInitRes.getResponse().getContentAsString())
                .path("data").path("idempotencyKey").asText();

        String webhookJson = """
                {
                  "idempotencyKey": "%s",
                  "orderId": "%s",
                  "eventType": "payment.succeeded"
                }
                """.formatted(idempotencyKey, qrisOrderId);
        mockMvc.perform(post("/api/v1/webhooks/qris")
                        .header("X-QRIS-Signature", qrisWebhookSecret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookJson))
                .andExpect(status().isOk());

        assertEquals(initialStock - 3, branchStockRepository.findStockQty(bsd.id(), product.id()).orElseThrow());
        long expectedAfterSales = shiftRepository.findById(shift.id()).orElseThrow().expectedCash();
        assertEquals(initialExpectedCash + cashGrandTotal, expectedAfterSales);

        // 3. Invalid PIN rejected
        String wrongPinVoid = """
                {
                  "supervisorPin": "9999",
                  "voidReason": "Wrong item"
                }
                """;
        mockMvc.perform(post("/api/v1/orders/" + qrisOrderId + "/void")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(wrongPinVoid))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("INVALID_SUPERVISOR_PIN"));

        // 4. Void QRIS order -> stock +1, shift expectedCash UNCHANGED
        String validVoid = """
                {
                  "supervisorPin": "1234",
                  "voidReason": "Customer changed mind"
                }
                """;
        mockMvc.perform(post("/api/v1/orders/" + qrisOrderId + "/void")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validVoid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("VOIDED"));

        assertEquals(initialStock - 2, branchStockRepository.findStockQty(bsd.id(), product.id()).orElseThrow());
        assertEquals(expectedAfterSales, shiftRepository.findById(shift.id()).orElseThrow().expectedCash());

        // 5. Void CASH order -> stock +2 (back to initial), shift expectedCash reduced by cashGrandTotal
        mockMvc.perform(post("/api/v1/orders/" + cashOrderId + "/void")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validVoid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("VOIDED"));

        assertEquals(initialStock, branchStockRepository.findStockQty(bsd.id(), product.id()).orElseThrow());
        assertEquals(initialExpectedCash, shiftRepository.findById(shift.id()).orElseThrow().expectedCash());

        // 6. Verify transaction history and audit log
        mockMvc.perform(get("/api/v1/orders")
                        .param("status", "VOIDED")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());

        mockMvc.perform(get("/api/v1/audit-logs")
                        .param("eventType", AuditEventType.VOID_TRANSACTION.name())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", bsd.id().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].eventType").value("VOID_TRANSACTION"));
    }

    private Shift ensureOpenShift(String token, UUID branchId, long openingCash) throws Exception {
        return shiftRepository.findOpenByBranchId(branchId).orElseGet(() -> {
            try {
                String body = "{\"openingCash\":" + openingCash + ",\"notes\":\"Test shift\"}";
                mockMvc.perform(post("/api/v1/shifts/open")
                                .header("Authorization", "Bearer " + token)
                                .header("X-Branch-Id", branchId.toString())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                        .andExpect(status().isCreated());
                return shiftRepository.findOpenByBranchId(branchId).orElseThrow();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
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
