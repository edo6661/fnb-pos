package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.domain.enums.ShiftStatus;
import com.kopinusa.pos.domain.enums.StockMutationType;
import com.kopinusa.pos.domain.enums.WebhookSignatureStatus;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.domain.model.Shift;
import com.kopinusa.pos.domain.model.StockMutation;
import com.kopinusa.pos.domain.model.WebhookLog;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.BranchStockRepository;
import com.kopinusa.pos.domain.repository.ProductRepository;
import com.kopinusa.pos.domain.repository.ShiftRepository;
import com.kopinusa.pos.domain.repository.StockMutationRepository;
import com.kopinusa.pos.domain.repository.WebhookLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** money and stock must move exactly once, also when requests race or repeat a product. */
@SpringBootTest
@ActiveProfiles("test")
class CheckoutIntegrityTest {

    private static final int PARALLEL_REQUESTS = 4;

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
    private StockMutationRepository stockMutationRepository;

    @Autowired
    private WebhookLogRepository webhookLogRepository;

    @Autowired
    private ShiftRepository shiftRepository;

    private MockMvc mockMvc;
    private String ownerToken;
    private Branch branch;
    private Product product;
    private Shift shift;

    @BeforeEach
    void setup() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        ownerToken = send(post("/api/v1/auth/demo-login"), "{\"role\":\"OWNER\"}").path("data").path("accessToken").asText();
        branch = branchRepository.findByCode("BSD").orElseThrow();
        product = productRepository.findAllWithModifiers(null, true).stream()
                .filter(p -> branchStockRepository.findStockQty(branch.id(), p.id()).orElse(0) >= 10)
                .findFirst()
                .orElseThrow();
        if (shiftRepository.findOpenByBranchId(branch.id()).isEmpty()) {
            send(authed("/api/v1/shifts/open"), "{\"openingCash\":100000}");
        }
        shift = shiftRepository.findOpenByBranchId(branch.id()).orElseThrow();
    }

    @Test
    void parallelCashCheckoutOfOneBillSettlesOnce() throws Exception {
        JsonNode bill = createTakeAway(null, 2);
        int stockBefore = stock();

        List<Integer> statuses = race(() -> authed("/api/v1/pos/orders/" + bill.path("id").asText() + "/checkout/cash")
                .content("{\"amountTendered\":1000000}"));

        assertEquals(1, statuses.stream().filter(s -> s == 200).count(), "statuses " + statuses);
        assertEquals(stockBefore - 2, stock());
        assertEquals(shift.expectedCash() + bill.path("grandTotal").asLong(), expectedCash());
    }

    @Test
    void parallelVoidOfOneSaleReturnsStockAndCashOnce() throws Exception {
        int stockBefore = stock();
        JsonNode sale = createTakeAway("CASH", 2);

        List<Integer> statuses = race(() -> authed("/api/v1/orders/" + sale.path("id").asText() + "/void")
                .content("{\"supervisorPin\":\"1234\",\"voidReason\":\"Double click\"}"));

        assertEquals(1, statuses.stream().filter(s -> s == 200).count(), "statuses " + statuses);
        assertEquals(stockBefore, stock());
        assertEquals(shift.expectedCash(), expectedCash());
    }

    @Test
    void sameProductOnTwoLinesKeepsStockLedgerContinuous() throws Exception {
        int stockBefore = stock();
        String line = "{\"productId\":\"" + product.id() + "\",\"modifierIds\":[],\"qty\":";
        JsonNode sale = createOrder("CASH", line + "2,\"notes\":\"less ice\"}," + line + "3}");
        String orderNumber = sale.path("orderNumber").asText();

        List<StockMutation> sold = ledger(orderNumber, StockMutationType.SALE).stream()
                .sorted(Comparator.comparing(StockMutation::stockBefore).reversed())
                .toList();
        assertEquals(2, sold.size());
        assertEquals(stockBefore, sold.getFirst().stockBefore());
        assertEquals(sold.getFirst().stockAfter(), sold.getLast().stockBefore());
        assertEquals(stockBefore - 5, sold.getLast().stockAfter());
        assertEquals(stockBefore - 5, stock());

        send(authed("/api/v1/orders/" + sale.path("id").asText() + "/void"),
                "{\"supervisorPin\":\"1234\",\"voidReason\":\"Ledger check\"}");
        List<StockMutation> returned = ledger(orderNumber, StockMutationType.VOID_RETURN).stream()
                .sorted(Comparator.comparing(StockMutation::stockBefore))
                .toList();
        assertEquals(stockBefore - 5, returned.getFirst().stockBefore());
        assertEquals(returned.getFirst().stockAfter(), returned.getLast().stockBefore());
        assertEquals(stockBefore, returned.getLast().stockAfter());
    }

    @Test
    void pendingQrisBillBlocksShiftClose() throws Exception {
        JsonNode pending = createTakeAway("QRIS", 1);
        assertEquals("PENDING_PAYMENT", pending.path("status").asText());

        mockMvc.perform(authed("/api/v1/shifts/" + shift.id() + "/close").content("{\"actualCash\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("OPEN_BILLS_EXIST"))
                .andExpect(jsonPath("$.error.details.occupiedTables[0].orderNumber")
                        .value(pending.path("orderNumber").asText()));
        assertEquals(ShiftStatus.OPEN, shiftRepository.findById(shift.id()).orElseThrow().status());

        send(authed("/api/v1/pos/orders/" + pending.path("id").asText() + "/cancel"), "");
    }

    @Test
    void rejectedWebhookIsLoggedAndDoesNotBurnTheRealPaymentKey() throws Exception {
        JsonNode pending = createTakeAway("QRIS", 1);
        String orderId = pending.path("id").asText();
        UUID key = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/webhooks/qris")
                        .header("X-QRIS-Signature", "forged")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"" + orderId + "\",\"idempotencyKey\":\"" + key
                                + "\",\"eventType\":\"PAYMENT_SUCCESS\"}"))
                .andExpect(status().isUnauthorized());
        WebhookLog rejected = webhookLogRepository.findByIdempotencyKey(key).orElseThrow();
        assertEquals(WebhookSignatureStatus.INVALID, rejected.signatureStatus());
        assertEquals(401, rejected.httpStatus());

        JsonNode paid = send(authed("/api/v1/pos/orders/" + orderId + "/qris/simulate-payment"),
                "{\"idempotencyKey\":\"" + key + "\"}").path("data");
        assertEquals("PAID", paid.path("orderStatus").asText());
        assertEquals(WebhookSignatureStatus.VERIFIED,
                webhookLogRepository.findByIdempotencyKey(key).orElseThrow().signatureStatus());
    }

    @Test
    void simulatedPaymentIsScopedToTheActiveBranch() throws Exception {
        JsonNode pending = createTakeAway("QRIS", 1);
        String path = "/api/v1/pos/orders/" + pending.path("id").asText() + "/qris/simulate-payment";
        String body = "{\"idempotencyKey\":\"" + UUID.randomUUID() + "\"}";

        mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post(path)
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", branchRepository.findByCode("KEMANG").orElseThrow().id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound());

        send(authed("/api/v1/pos/orders/" + pending.path("id").asText() + "/cancel"), "");
    }

    private JsonNode createTakeAway(String paymentMethod, int qty) throws Exception {
        return createOrder(paymentMethod, "{\"productId\":\"" + product.id() + "\",\"qty\":" + qty + ",\"modifierIds\":[]}");
    }

    private JsonNode createOrder(String paymentMethod, String itemsJson) throws Exception {
        String method = paymentMethod == null ? "null" : "\"" + paymentMethod + "\"";
        return send(authed("/api/v1/pos/orders"),
                "{\"orderType\":\"TAKE_AWAY\",\"paymentMethod\":" + method
                        + ",\"amountTendered\":1000000,\"items\":[" + itemsJson + "]}").path("data");
    }

    private MockHttpServletRequestBuilder authed(String path) {
        return post(path)
                .header("Authorization", "Bearer " + ownerToken)
                .header("X-Branch-Id", branch.id().toString())
                .contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode send(MockHttpServletRequestBuilder request, String body) throws Exception {
        String response = mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response);
    }

    private List<Integer> race(java.util.function.Supplier<MockHttpServletRequestBuilder> request) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(PARALLEL_REQUESTS)) {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < PARALLEL_REQUESTS; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return mockMvc.perform(request.get()).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            return statuses;
        }
    }

    private int stock() {
        return branchStockRepository.findStockQty(branch.id(), product.id()).orElseThrow();
    }

    private long expectedCash() {
        return shiftRepository.findById(shift.id()).orElseThrow().expectedCash();
    }

    private List<StockMutation> ledger(String orderNumber, StockMutationType type) {
        return stockMutationRepository.findFiltered(branch.id(), product.id(), type, null, null).stream()
                .filter(m -> orderNumber.equals(m.referenceId()))
                .toList();
    }
}
