package com.kopinusa.pos.usecase.pos;

import com.kopinusa.pos.domain.enums.OrderStatus;
import com.kopinusa.pos.domain.enums.PaymentMethod;
import com.kopinusa.pos.domain.enums.WebhookSignatureStatus;
import com.kopinusa.pos.domain.exception.BusinessRuleException;
import com.kopinusa.pos.domain.exception.ResourceNotFoundException;
import com.kopinusa.pos.domain.exception.UnauthorizedException;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.domain.model.WebhookLog;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.OrderRepository;
import com.kopinusa.pos.domain.repository.WebhookLogRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
public class QrisWebhookUseCase {

    private final BranchRepository branchRepository;
    private final OrderRepository orderRepository;
    private final WebhookLogRepository webhookLogRepository;
    private final PosSettlementHelper settlementHelper;
    private final String webhookSecret;

    public QrisWebhookUseCase(
            BranchRepository branchRepository,
            OrderRepository orderRepository,
            WebhookLogRepository webhookLogRepository,
            PosSettlementHelper settlementHelper,
            @Value("${app.qris.webhook-secret}") String webhookSecret
    ) {
        this.branchRepository = branchRepository;
        this.orderRepository = orderRepository;
        this.webhookLogRepository = webhookLogRepository;
        this.settlementHelper = settlementHelper;
        this.webhookSecret = webhookSecret;
    }

    public record QrisWebhookCommand(
            UUID orderId,
            UUID idempotencyKey,
            String eventType
    ) {
    }

    public record QrisWebhookResult(
            UUID orderId,
            UUID idempotencyKey,
            OrderStatus orderStatus,
            boolean duplicate,
            WebhookSignatureStatus signatureStatus,
            String message
    ) {
    }

    // a rejected signature still commits its log row, otherwise the inspector could never show it
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public QrisWebhookResult processWebhook(QrisWebhookCommand cmd, String signatureHeader, String rawRequestJson) {
        // lock before reading, so a retried webhook or a parallel cash checkout sees the settled order
        orderRepository.findBranchIdByOrderId(cmd.orderId()).ifPresent(branchRepository::lockForUpdate);
        Order order = orderRepository.findByIdWithItems(cmd.orderId())
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found"));

        WebhookSignatureStatus sigStatus = verifySignature(cmd.orderId(), cmd.idempotencyKey(), signatureHeader);
        if (sigStatus != WebhookSignatureStatus.VERIFIED) {
            String errorResponse = "{\"success\":false,\"code\":\"INVALID_WEBHOOK_SIGNATURE\"}";
            if (webhookLogRepository.findByIdempotencyKey(cmd.idempotencyKey()).isEmpty()) {
                webhookLogRepository.save(new WebhookLog(
                        null,
                        order.id(),
                        order.branchId(),
                        cmd.idempotencyKey(),
                        cmd.eventType(),
                        sigStatus,
                        401,
                        false,
                        rawRequestJson,
                        errorResponse,
                        null
                ));
            }
            throw new UnauthorizedException("INVALID_WEBHOOK_SIGNATURE", "Webhook signature is missing or invalid");
        }

        // idempotency guard: duplicate key never re-deducts stock or re-settles order
        Optional<WebhookLog> existing = webhookLogRepository.findByIdempotencyKey(cmd.idempotencyKey());
        if (existing.isPresent() && existing.get().signatureStatus() == WebhookSignatureStatus.VERIFIED) {
            return new QrisWebhookResult(
                    order.id(),
                    cmd.idempotencyKey(),
                    order.status(),
                    true,
                    WebhookSignatureStatus.VERIFIED,
                    "200 OK (Idempotent Duplicate Ignored)"
            );
        }

        // a forged call must not burn the key of the real payment, so its row is replaced
        UUID rejectedLogId = existing.map(WebhookLog::id).orElse(null);

        if (order.status() == OrderStatus.PAID) {
            String responseJson = "{\"success\":true,\"duplicate\":true,\"message\":\"Order already PAID\"}";
            webhookLogRepository.save(new WebhookLog(
                    rejectedLogId,
                    order.id(),
                    order.branchId(),
                    cmd.idempotencyKey(),
                    cmd.eventType(),
                    WebhookSignatureStatus.VERIFIED,
                    200,
                    true,
                    rawRequestJson,
                    responseJson,
                    null
            ));
            return new QrisWebhookResult(
                    order.id(),
                    cmd.idempotencyKey(),
                    OrderStatus.PAID,
                    true,
                    WebhookSignatureStatus.VERIFIED,
                    "200 OK (Idempotent Duplicate Ignored)"
            );
        }

        if (order.status() != OrderStatus.PENDING_PAYMENT && order.status() != OrderStatus.OPEN_BILL) {
            throw new BusinessRuleException(
                    "INVALID_ORDER_STATE",
                    "Order cannot be settled via QRIS in status " + order.status()
            );
        }

        Order paidOrder = settlementHelper.settleOrderAsPaid(
                order,
                PaymentMethod.QRIS,
                order.grandTotal(),
                0L,
                order.cashierId()
        );

        String responseJson = "{\"success\":true,\"duplicate\":false,\"status\":\"PAID\",\"orderNumber\":\""
                + paidOrder.orderNumber() + "\"}";
        webhookLogRepository.save(new WebhookLog(
                rejectedLogId,
                paidOrder.id(),
                paidOrder.branchId(),
                cmd.idempotencyKey(),
                cmd.eventType(),
                WebhookSignatureStatus.VERIFIED,
                200,
                false,
                rawRequestJson,
                responseJson,
                null
        ));

        return new QrisWebhookResult(
                paidOrder.id(),
                cmd.idempotencyKey(),
                paidOrder.status(),
                false,
                WebhookSignatureStatus.VERIFIED,
                "Payment confirmed"
        );
    }

    /**
     * sandbox stand-in for the payment provider: signs the callback on the server,
     * so the webhook secret never reaches the browser.
     */
    @Transactional
    public QrisWebhookResult simulateProviderCallback(UUID branchId, QrisWebhookCommand cmd, String rawRequestJson) {
        orderRepository.findBranchIdByOrderId(cmd.orderId())
                .filter(branchId::equals)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found"));
        String signature = computeHmacSha256(cmd.orderId() + ":" + cmd.idempotencyKey());
        return processWebhook(cmd, signature, rawRequestJson);
    }

    public WebhookSignatureStatus verifySignature(UUID orderId, UUID idempotencyKey, String signatureHeader) {
        if (signatureHeader == null || signatureHeader.isBlank()) {
            return WebhookSignatureStatus.MISSING;
        }
        String trimmed = signatureHeader.trim();
        if (MessageDigest.isEqual(
                trimmed.getBytes(StandardCharsets.UTF_8),
                webhookSecret.getBytes(StandardCharsets.UTF_8)
        )) {
            return WebhookSignatureStatus.VERIFIED;
        }

        String expectedHmac = computeHmacSha256(orderId + ":" + idempotencyKey);
        if (MessageDigest.isEqual(
                trimmed.toLowerCase().getBytes(StandardCharsets.UTF_8),
                expectedHmac.toLowerCase().getBytes(StandardCharsets.UTF_8)
        )) {
            return WebhookSignatureStatus.VERIFIED;
        }
        return WebhookSignatureStatus.INVALID;
    }

    public String computeHmacSha256(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(raw);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256", ex);
        }
    }
}
