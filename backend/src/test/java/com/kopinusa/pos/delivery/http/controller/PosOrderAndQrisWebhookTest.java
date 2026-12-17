package com.kopinusa.pos.delivery.http.controller;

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
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class PosOrderAndQrisWebhookTest {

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
    void openBillDoesNotDeductStockAndMoveTableTransfersOccupancy() throws Exception {
        String cashierToken = demoLogin("CASHIER");
        Branch bsd = branchRepository.findByCode("BSD").orElseThrow();
        Product product = productRepository.findAllWithModifiers(null, true).getFirst();
        List<DiningTable> tables = diningTableRepository.findByBranchIdOrdered(bsd.id(), true).stream()
                .filter(t -> t.status() == TableStatus.AVAILABLE)
                .toList();
        DiningTable tableA = tables.get(0);
        DiningTable tableB = tables.get(1);

        int stockBefore = branchStockRepository.findStockQty(bsd.id(), product.id()).orElseThrow();

        String createBody = """
                {
                  "orderType": "DINE_IN",
                  "tableId": "%s",
                  "discountPercent": 0,
                  "items": [
                    { "productId": "%s", "qty": 2 }
                  ]
                }
                """.formatted(tableA.id(), product.id());

        MvcResult createRes = mockMvc.perform(post("/api/v1/pos/orders")
                        .header("Authorization", "Bearer " + cashierToken)
                        .header("X-Branch-Id", bsd.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("OPEN_BILL"))
                .andReturn();

        UUID orderId = UUID.fromString(
                objectMapper.readTree(createRes.getResponse().getContentAsString())
                        .get("data").get("id").asString()
        );

        // OPEN_BILL must NOT deduct stock
        int stockAfterOpenBill = branchStockRepository.findStockQty(bsd.id(), product.id()).orElseThrow();
        assertEquals(stockBefore, stockAfterOpenBill);
        assertEquals(TableStatus.OCCUPIED, diningTableRepository.findById(tableA.id()).orElseThrow().status());

        // Move table A -> table B
        mockMvc.perform(post("/api/v1/pos/orders/" + orderId + "/move-table")
                        .header("Authorization", "Bearer " + cashierToken)
                        .header("X-Branch-Id", bsd.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetTableId\":\"" + tableB.id() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tableId").value(tableB.id().toString()));

        assertEquals(TableStatus.AVAILABLE, diningTableRepository.findById(tableA.id()).orElseThrow().status());
        assertEquals(TableStatus.OCCUPIED, diningTableRepository.findById(tableB.id()).orElseThrow().status());

        // Cancel order frees table B without touching stock
        mockMvc.perform(post("/api/v1/pos/orders/" + orderId + "/cancel")
                        .header("Authorization", "Bearer " + cashierToken)
                        .header("X-Branch-Id", bsd.id().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        assertEquals(TableStatus.AVAILABLE, diningTableRepository.findById(tableB.id()).orElseThrow().status());
        assertEquals(stockBefore, branchStockRepository.findStockQty(bsd.id(), product.id()).orElseThrow());
    }

    @Test
    void cashCheckoutAndDiscountPinGuardrailAndShiftExpectedCash() throws Exception {
        String cashierToken = demoLogin("CASHIER");
        Branch bsd = branchRepository.findByCode("BSD").orElseThrow();
        Product product = productRepository.findAllWithModifiers(null, true).getFirst();

        int stockBefore = branchStockRepository.findStockQty(bsd.id(), product.id()).orElseThrow();
        Shift shiftBefore = shiftRepository.findOpenByBranchId(bsd.id()).orElseThrow();

        // Discount 20% without PIN -> 422 SUPERVISOR_PIN_REQUIRED
        String missingPinBody = """
                {
                  "orderType": "TAKE_AWAY",
                  "discountPercent": 20,
                  "paymentMethod": "CASH",
                  "amountTendered": 100000,
                  "items": [
                    { "productId": "%s", "qty": 1 }
                  ]
                }
                """.formatted(product.id());

        mockMvc.perform(post("/api/v1/pos/orders")
                        .header("Authorization", "Bearer " + cashierToken)
                        .header("X-Branch-Id", bsd.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(missingPinBody))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.error.code").value("SUPERVISOR_PIN_REQUIRED"));

        // Discount 20% with valid PIN 1234 -> 201 PAID
        String validPinBody = """
                {
                  "orderType": "TAKE_AWAY",
                  "discountPercent": 20,
                  "supervisorPin": "1234",
                  "paymentMethod": "CASH",
                  "amountTendered": 100000,
                  "items": [
                    { "productId": "%s", "qty": 1 }
                  ]
                }
                """.formatted(product.id());

        MvcResult paidRes = mockMvc.perform(post("/api/v1/pos/orders")
                        .header("Authorization", "Bearer " + cashierToken)
                        .header("X-Branch-Id", bsd.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPinBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.approvedByPin").value(true))
                .andReturn();

        long grandTotal = objectMapper.readTree(paidRes.getResponse().getContentAsString())
                .get("data").get("grandTotal").asLong();

        assertEquals(stockBefore - 1, branchStockRepository.findStockQty(bsd.id(), product.id()).orElseThrow());
        Shift shiftAfter = shiftRepository.findOpenByBranchId(bsd.id()).orElseThrow();
        assertEquals(shiftBefore.expectedCash() + grandTotal, shiftAfter.expectedCash());
    }

    @Test
    void qrisWebhookDeductsStockOnceAndIgnoresDuplicateIdempotencyKey() throws Exception {
        String cashierToken = demoLogin("CASHIER");
        Branch bsd = branchRepository.findByCode("BSD").orElseThrow();
        Product product = productRepository.findAllWithModifiers(null, true).getFirst();

        int stockBefore = branchStockRepository.findStockQty(bsd.id(), product.id()).orElseThrow();

        String createBody = """
                {
                  "orderType": "TAKE_AWAY",
                  "discountPercent": 0,
                  "items": [
                    { "productId": "%s", "qty": 2 }
                  ]
                }
                """.formatted(product.id());

        MvcResult createRes = mockMvc.perform(post("/api/v1/pos/orders")
                        .header("Authorization", "Bearer " + cashierToken)
                        .header("X-Branch-Id", bsd.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andReturn();

        UUID orderId = UUID.fromString(
                objectMapper.readTree(createRes.getResponse().getContentAsString())
                        .get("data").get("id").asString()
        );

        MvcResult qrisInitRes = mockMvc.perform(post("/api/v1/pos/orders/" + orderId + "/qris")
                        .header("Authorization", "Bearer " + cashierToken)
                        .header("X-Branch-Id", bsd.id().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_PAYMENT"))
                .andReturn();

        String idempotencyKey = objectMapper.readTree(qrisInitRes.getResponse().getContentAsString())
                .get("data").get("idempotencyKey").asString();

        String webhookBody = """
                {
                  "orderId": "%s",
                  "idempotencyKey": "%s",
                  "eventType": "payment.succeeded"
                }
                """.formatted(orderId, idempotencyKey);

        // Missing signature -> 401
        mockMvc.perform(post("/api/v1/webhooks/qris")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookBody))
                .andExpect(status().isUnauthorized());

        // First valid webhook -> PAID & stock deducted by 2
        mockMvc.perform(post("/api/v1/webhooks/qris")
                        .header("X-QRIS-Signature", qrisWebhookSecret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("PAID"))
                .andExpect(jsonPath("$.data.duplicate").value(false));

        assertEquals(stockBefore - 2, branchStockRepository.findStockQty(bsd.id(), product.id()).orElseThrow());

        // Duplicate webhook with same idempotencyKey -> 200 OK duplicate=true & ZERO extra deduction
        mockMvc.perform(post("/api/v1/webhooks/qris")
                        .header("X-QRIS-Signature", qrisWebhookSecret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.duplicate").value(true));

        assertEquals(stockBefore - 2, branchStockRepository.findStockQty(bsd.id(), product.id()).orElseThrow());
    }

    @Test
    void verifyPinRejectsInvalidPinAndAcceptsValidPin() throws Exception {
        String cashierToken = demoLogin("CASHIER");

        mockMvc.perform(post("/api/v1/pos/verify-pin")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pin\":\"\"}"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.error.code").value("SUPERVISOR_PIN_REQUIRED"));

        mockMvc.perform(post("/api/v1/pos/verify-pin")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pin\":\"9999\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("INVALID_SUPERVISOR_PIN"));

        mockMvc.perform(post("/api/v1/pos/verify-pin")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pin\":\"1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.verified").value(true));
    }

    private String demoLogin(String role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/demo-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"" + role + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.get("data").get("accessToken").asString();
    }
}
