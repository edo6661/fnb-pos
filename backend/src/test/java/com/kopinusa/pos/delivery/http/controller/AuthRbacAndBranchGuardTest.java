package com.kopinusa.pos.delivery.http.controller;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.repository.BranchRepository;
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

import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AuthRbacAndBranchGuardTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void demoLoginAndMeEndpointReturnExpectedRoleAndBranch() throws Exception {
        String cashierToken = demoLogin("CASHIER");

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + cashierToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.role").value("CASHIER"))
                .andExpect(jsonPath("$.data.assignedBranch.code").value("BSD"));
    }

    @Test
    void cashierIsBlockedFromOwnerMasterMutationsWith403() throws Exception {
        String cashierToken = demoLogin("CASHIER");

        mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"slug":"seasonal","name":"Seasonal","sortOrder":5,"active":true}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        mockMvc.perform(post("/api/v1/tables")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"T99","name":"Meja 99","capacity":4,"active":true}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void cashierIsBlockedFromCrossBranchAndAllBranchesAccessWith403() throws Exception {
        String cashierToken = demoLogin("CASHIER");
        UUID kemangBranchId = branchRepository.findByCode("KEMANG")
                .map(Branch::id)
                .orElseThrow();

        mockMvc.perform(get("/api/v1/tables")
                        .header("Authorization", "Bearer " + cashierToken)
                        .header("X-Branch-Id", kemangBranchId.toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("BRANCH_ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/menus")
                        .header("Authorization", "Bearer " + cashierToken)
                        .header("X-Branch-Id", "ALL"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("BRANCH_ACCESS_DENIED"));
    }

    @Test
    void ownerOperationalEndpointRejectsAllBranchesWith422WhileMonitoringAllowsAll() throws Exception {
        String ownerToken = demoLogin("OWNER");
        UUID bsdBranchId = branchRepository.findByCode("BSD")
                .map(Branch::id)
                .orElseThrow();

        mockMvc.perform(get("/api/v1/menus")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/tables")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", "ALL"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("BRANCH_SELECTION_REQUIRED"));

        mockMvc.perform(post("/api/v1/tables")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", "ALL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"T98","name":"Meja 98","capacity":4,"active":true}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("BRANCH_SELECTION_REQUIRED"));

        mockMvc.perform(get("/api/v1/tables")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Branch-Id", bsdBranchId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    private String demoLogin(String role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/demo-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"" + role + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();

        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asText();
    }
}
