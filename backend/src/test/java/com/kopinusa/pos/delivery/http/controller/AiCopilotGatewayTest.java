package com.kopinusa.pos.delivery.http.controller;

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

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.ai.service-url=http://127.0.0.1:59999")
@ActiveProfiles("test")
class AiCopilotGatewayTest {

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
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    private String demoLoginToken(String role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/demo-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"" + role + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.get("data").get("accessToken").asText();
    }

    @Test
    void cashierIsBlockedFromAiCopilotAndActions() throws Exception {
        String cashierToken = demoLoginToken("CASHIER");

        mockMvc.perform(post("/api/v1/ai/copilot/chat")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\":\"cek omzet\",\"language\":\"id\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/ai/actions/draft-restock")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actionKey\":\"k1\",\"productId\":\"" + UUID.randomUUID() + "\",\"qty\":20}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerChatReturnsGracefulFallbackWhenPythonServiceUnavailable() throws Exception {
        String ownerToken = demoLoginToken("OWNER");

        mockMvc.perform(post("/api/v1/ai/copilot/chat")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", "ALL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\":\"Bandingkan omzet 7 hari terakhir\",\"language\":\"id\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.fallback").value(true));
    }

    @Test
    void ownerActionsAreIdempotentByActionKey() throws Exception {
        String ownerToken = demoLoginToken("OWNER");
        Branch bsd = branchRepository.findByCode("BSD").orElseThrow();
        Product product = productRepository.findAllWithModifiers(null, true).getFirst();

        int stockBefore = branchStockRepository.findStockQty(bsd.id(), product.id()).orElse(0);
        String restockKey = "test-restock-" + UUID.randomUUID();
        String restockBody = """
                {
                  "actionKey": "%s",
                  "branchId": "%s",
                  "productId": "%s",
                  "qty": 20,
                  "notes": "AI test restock"
                }
                """.formatted(restockKey, bsd.id(), product.id());

        // first call applies +20
        mockMvc.perform(post("/api/v1/ai/actions/draft-restock")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", bsd.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restockBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyApplied").value(false));

        // second call with same actionKey is idempotent
        mockMvc.perform(post("/api/v1/ai/actions/draft-restock")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", bsd.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restockBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyApplied").value(true));

        int stockAfter = branchStockRepository.findStockQty(bsd.id(), product.id()).orElse(0);
        assertEquals(stockBefore + 20, stockAfter);

        // promo discount idempotency
        String promoKey = "test-promo-" + UUID.randomUUID();
        String promoBody = """
                {
                  "actionKey": "%s",
                  "productId": "%s",
                  "discountPercent": 15,
                  "reason": "AI slow-moving promo"
                }
                """.formatted(promoKey, product.id());

        mockMvc.perform(post("/api/v1/ai/actions/promo-discount")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promoBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyApplied").value(false));

        mockMvc.perform(post("/api/v1/ai/actions/promo-discount")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promoBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyApplied").value(true));

        Product reloaded = productRepository.findByIdWithModifiers(product.id()).orElseThrow();
        assertEquals(15, reloaded.promoDiscountPercent());
    }

    @Test
    void ownerActionsHandleLongActionKeyOver64Chars() throws Exception {
        String ownerToken = demoLoginToken("OWNER");
        Branch bsd = branchRepository.findByCode("BSD").orElseThrow();
        Product product = productRepository.findAllWithModifiers(null, true).getFirst();

        // matches ai-service format: restock:<branch_uuid>:<product_uuid> (> 64 chars)
        String longRestockKey = "restock:" + bsd.id() + ":" + product.id();
        String restockBody = """
                {
                  "actionKey": "%s",
                  "branchId": "%s",
                  "productId": "%s",
                  "qty": 5,
                  "notes": "Long actionKey test"
                }
                """.formatted(longRestockKey, bsd.id(), product.id());

        mockMvc.perform(post("/api/v1/ai/actions/draft-restock")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", bsd.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restockBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyApplied").value(false));

        mockMvc.perform(post("/api/v1/ai/actions/draft-restock")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", bsd.id().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restockBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyApplied").value(true));

        String longPromoKey = "promo:" + UUID.randomUUID() + ":" + product.id();
        String promoBody = """
                {
                  "actionKey": "%s",
                  "productId": "%s",
                  "discountPercent": 10,
                  "reason": "Long promo actionKey test"
                }
                """.formatted(longPromoKey, product.id());

        mockMvc.perform(post("/api/v1/ai/actions/promo-discount")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promoBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyApplied").value(false));
    }
}
