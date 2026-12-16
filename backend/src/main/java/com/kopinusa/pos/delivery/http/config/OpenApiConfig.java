package com.kopinusa.pos.delivery.http.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI kopinusaOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("KopiNusa F&B POS & AI Back-Office API")
                        .version("v1")
                        .description("REST API for KopiNusa multi-branch F&B POS, Inventory Ledger, Shift Reconciliation, and AI Copilot"));
    }
}
