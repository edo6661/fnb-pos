package com.kopinusa.pos.usecase.webhook;

import com.kopinusa.pos.domain.enums.WebhookSignatureStatus;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.PagedData;
import com.kopinusa.pos.domain.model.WebhookLog;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.WebhookLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class WebhookLogUseCase {

    private static final ZoneId WIB_ZONE = ZoneId.of("Asia/Jakarta");

    private final WebhookLogRepository webhookLogRepository;
    private final BranchRepository branchRepository;

    public WebhookLogUseCase(WebhookLogRepository webhookLogRepository, BranchRepository branchRepository) {
        this.webhookLogRepository = webhookLogRepository;
        this.branchRepository = branchRepository;
    }

    public record EnrichedWebhookLog(
            WebhookLog log,
            String branchName
    ) {
    }

    @Transactional(readOnly = true)
    public PagedData<EnrichedWebhookLog> listWebhookLogs(
            UUID branchIdOrNull,
            WebhookSignatureStatus signatureStatus,
            Boolean duplicate,
            LocalDate fromDateWib,
            LocalDate toDateWib,
            int page,
            int size
    ) {
        Instant from = fromDateWib != null ? fromDateWib.atStartOfDay(WIB_ZONE).toInstant() : null;
        Instant to = toDateWib != null ? toDateWib.plusDays(1).atStartOfDay(WIB_ZONE).toInstant().minusNanos(1) : null;

        PagedData<WebhookLog> paged = webhookLogRepository.findFiltered(
                branchIdOrNull,
                signatureStatus,
                duplicate,
                from,
                to,
                page,
                size
        );

        Map<UUID, String> branchNames = new HashMap<>();
        for (Branch b : branchRepository.findAll()) {
            branchNames.put(b.id(), b.name());
        }

        List<EnrichedWebhookLog> enriched = paged.content().stream()
                .map(log -> new EnrichedWebhookLog(log, branchNames.getOrDefault(log.branchId(), "")))
                .toList();

        return new PagedData<>(
                enriched,
                paged.page(),
                paged.size(),
                paged.totalElements(),
                paged.totalPages()
        );
    }
}
