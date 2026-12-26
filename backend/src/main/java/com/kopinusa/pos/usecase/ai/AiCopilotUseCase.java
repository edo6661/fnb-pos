package com.kopinusa.pos.usecase.ai;

import com.kopinusa.pos.delivery.http.dto.request.AiChatRequest.ChatHistoryItem;
import com.kopinusa.pos.delivery.http.dto.response.AiChatResponse;
import com.kopinusa.pos.delivery.http.dto.response.AiChatResponse.ActionCardPayload;
import com.kopinusa.pos.delivery.http.dto.response.AiChatResponse.ChartPayload;
import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.usecase.security.BranchGuard;
import com.kopinusa.pos.usecase.security.BranchGuard.BranchContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AiCopilotUseCase {

    private static final Logger log = LoggerFactory.getLogger(AiCopilotUseCase.class);
    private static final int RATE_LIMIT_MAX_REQUESTS = 20;
    private static final Duration RATE_LIMIT_WINDOW = Duration.ofMinutes(1);

    private final BranchGuard branchGuard;
    private final RestClient restClient;
    private final boolean aiEnabled;
    private final String aiServiceSecret;
    private final Map<UUID, Deque<Instant>> rateLimitBuckets = new ConcurrentHashMap<>();

    public AiCopilotUseCase(
            BranchGuard branchGuard,
            @Value("${app.ai.enabled:true}") boolean aiEnabled,
            @Value("${app.ai.service-url:http://localhost:8001}") String aiServiceUrl,
            @Value("${app.ai.service-secret:dev-ai-service-secret}") String aiServiceSecret
    ) {
        this.branchGuard = branchGuard;
        this.aiEnabled = aiEnabled;
        this.aiServiceSecret = aiServiceSecret;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(25));

        this.restClient = RestClient.builder()
                .baseUrl(aiServiceUrl)
                .requestFactory(factory)
                .build();
    }

    public AiChatResponse chat(
            UUID ownerUserId,
            UserRole role,
            UUID assignedBranchId,
            String requestedBranch,
            String prompt,
            String language,
            List<ChatHistoryItem> history
    ) {
        String lang = "en".equalsIgnoreCase(language) ? "en" : "id";
        BranchContext context = branchGuard.resolveMonitoringBranch(role, assignedBranchId, requestedBranch);
        String branchScope = context.allBranches() ? "ALL" : context.branchId().toString();

        if (!aiEnabled) {
            return fallbackResponse(
                    lang,
                    "AI Copilot sedang dinonaktifkan sementara.",
                    "AI Copilot is currently disabled.",
                    "Gateway: AI_ENABLED=false"
            );
        }

        if (isRateLimited(ownerUserId)) {
            return fallbackResponse(
                    lang,
                    "Batas permintaan AI Copilot tercapai. Silakan tunggu 1 menit sebelum mencoba lagi.",
                    "AI Copilot rate limit reached. Please wait 1 minute before trying again.",
                    "Gateway: rate limit exceeded"
            );
        }

        try {
            List<PythonChatHistoryItem> sanitizedHistory = sanitizeHistory(history);
            PythonChatRequest payload = new PythonChatRequest(
                    prompt.trim(),
                    branchScope,
                    lang,
                    ownerUserId,
                    sanitizedHistory
            );
            PythonChatResponse response = restClient.post()
                    .uri("/copilot/chat")
                    .header("X-AI-Service-Secret", aiServiceSecret)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(PythonChatResponse.class);

            if (response == null) {
                return fallbackResponse(
                        lang,
                        "Layanan AI Copilot tidak mengembalikan respons.",
                        "AI Copilot service returned an empty response.",
                        "Gateway: empty response"
                );
            }

            return new AiChatResponse(
                    response.answer(),
                    response.trace() != null ? response.trace() : List.of(),
                    response.sql(),
                    response.chart(),
                    response.action_card(),
                    response.fallback(),
                    response.backup()
            );
        } catch (Exception ex) {
            log.warn("AI service call failed: {}", ex.getMessage());
            return fallbackResponse(
                    lang,
                    "Layanan AI Copilot sedang tidak tersedia atau timeout. Silakan coba lagi sebentar.",
                    "AI Copilot service is temporarily unavailable or timed out. Please try again shortly.",
                    "Gateway: fallback (" + ex.getClass().getSimpleName() + ")"
            );
        }
    }

    private boolean isRateLimited(UUID userId) {
        Instant now = Instant.now();
        Instant cutoff = now.minus(RATE_LIMIT_WINDOW);
        Deque<Instant> timestamps = rateLimitBuckets.computeIfAbsent(userId, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= RATE_LIMIT_MAX_REQUESTS) {
                return true;
            }
            timestamps.addLast(now);
            return false;
        }
    }

    private AiChatResponse fallbackResponse(String lang, String idMsg, String enMsg, String traceStep) {
        return new AiChatResponse(
                "en".equals(lang) ? enMsg : idMsg,
                List.of(traceStep),
                null,
                null,
                null,
                true,
                false
        );
    }

    private List<PythonChatHistoryItem> sanitizeHistory(List<ChatHistoryItem> history) {
        if (history == null || history.isEmpty()) {
            return List.of();
        }
        List<PythonChatHistoryItem> valid = history.stream()
                .filter(item -> item != null && item.content() != null && !item.content().isBlank())
                .map(item -> {
                    String normalizedRole = "assistant".equalsIgnoreCase(item.role()) ? "assistant" : "user";
                    String trimmed = item.content().trim();
                    String bounded = trimmed.length() > 2000 ? trimmed.substring(0, 2000) : trimmed;
                    return new PythonChatHistoryItem(normalizedRole, bounded);
                })
                .toList();
        int fromIndex = Math.max(0, valid.size() - 6);
        return valid.subList(fromIndex, valid.size());
    }

    private record PythonChatHistoryItem(
            String role,
            String content
    ) {
    }

    private record PythonChatRequest(
            String prompt,
            String branch_id,
            String language,
            UUID owner_user_id,
            List<PythonChatHistoryItem> history
    ) {
    }

    private record PythonChatResponse(
            String answer,
            List<String> trace,
            String sql,
            ChartPayload chart,
            ActionCardPayload action_card,
            boolean fallback,
            boolean backup
    ) {
    }
}
