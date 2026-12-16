package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.request.QrisWebhookRequest;
import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.QrisWebhookResponse;
import com.kopinusa.pos.usecase.pos.QrisWebhookUseCase;
import com.kopinusa.pos.usecase.pos.QrisWebhookUseCase.QrisWebhookCommand;
import com.kopinusa.pos.usecase.pos.QrisWebhookUseCase.QrisWebhookResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api/v1/webhooks")
public class WebhookController {

    private final QrisWebhookUseCase qrisWebhookUseCase;
    private final ObjectMapper objectMapper;

    public WebhookController(QrisWebhookUseCase qrisWebhookUseCase, ObjectMapper objectMapper) {
        this.qrisWebhookUseCase = qrisWebhookUseCase;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/qris")
    public ApiResponse<QrisWebhookResponse> handleQrisWebhook(
            @RequestHeader(value = "X-QRIS-Signature", required = false) String signature,
            @Valid @RequestBody QrisWebhookRequest request
    ) {
        String rawJson = serializeRequest(request);
        QrisWebhookResult result = qrisWebhookUseCase.processWebhook(
                new QrisWebhookCommand(request.orderId(), request.idempotencyKey(), request.eventType()),
                signature,
                rawJson
        );
        return ApiResponse.ok(result.message(), QrisWebhookResponse.from(result));
    }

    private String serializeRequest(QrisWebhookRequest request) {
        try {
            return objectMapper.writeValueAsString(request);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
