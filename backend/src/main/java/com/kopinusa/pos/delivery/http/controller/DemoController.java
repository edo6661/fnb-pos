package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.usecase.seed.DemoSeedUseCase;
import com.kopinusa.pos.usecase.seed.DemoSeedUseCase.DemoResetSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/demo")
@Tag(name = "Demo", description = "Demo dataset reset and relative-WIB seeding")
public class DemoController {

    private final DemoSeedUseCase demoSeedUseCase;

    public DemoController(DemoSeedUseCase demoSeedUseCase) {
        this.demoSeedUseCase = demoSeedUseCase;
    }

    @PostMapping("/reset")
    @Operation(summary = "Reset demo database to clean 30-day relative-WIB state")
    public ApiResponse<DemoResetSummary> resetDemo() {
        DemoResetSummary summary = demoSeedUseCase.resetDemoData();
        return ApiResponse.ok("Demo dataset reset to clean 30-day WIB state", summary);
    }
}
