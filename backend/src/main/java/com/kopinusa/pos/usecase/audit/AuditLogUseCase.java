package com.kopinusa.pos.usecase.audit;

import com.kopinusa.pos.domain.enums.AuditEventType;
import com.kopinusa.pos.domain.model.AuditLog;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.User;
import com.kopinusa.pos.domain.repository.AuditLogRepository;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.UserRepository;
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
public class AuditLogUseCase {

    private static final ZoneId WIB_ZONE = ZoneId.of("Asia/Jakarta");

    private final AuditLogRepository auditLogRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;

    public AuditLogUseCase(
            AuditLogRepository auditLogRepository,
            BranchRepository branchRepository,
            UserRepository userRepository
    ) {
        this.auditLogRepository = auditLogRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
    }

    public record EnrichedAuditLog(
            AuditLog log,
            String branchName,
            String actorName,
            String approverName
    ) {
    }

    @Transactional(readOnly = true)
    public List<EnrichedAuditLog> listAuditLogs(
            UUID branchIdOrNull,
            AuditEventType eventType,
            LocalDate fromDateWib,
            LocalDate toDateWib
    ) {
        Instant from = fromDateWib != null ? fromDateWib.atStartOfDay(WIB_ZONE).toInstant() : null;
        Instant to = toDateWib != null ? toDateWib.plusDays(1).atStartOfDay(WIB_ZONE).toInstant().minusNanos(1) : null;

        List<AuditLog> logs = auditLogRepository.findFiltered(branchIdOrNull, eventType, from, to);

        Map<UUID, String> branchNames = new HashMap<>();
        for (Branch b : branchRepository.findAll()) {
            branchNames.put(b.id(), b.name());
        }
        Map<UUID, String> userNames = new HashMap<>();

        return logs.stream().map(log -> {
            String branchName = log.branchId() != null ? branchNames.getOrDefault(log.branchId(), "") : "ALL";
            String actorName = resolveUserName(userNames, log.actorUserId());
            String approverName = log.approverUserId() != null ? resolveUserName(userNames, log.approverUserId()) : null;
            return new EnrichedAuditLog(log, branchName, actorName, approverName);
        }).toList();
    }

    private String resolveUserName(Map<UUID, String> cache, UUID userId) {
        if (userId == null) {
            return null;
        }
        return cache.computeIfAbsent(userId, id -> userRepository.findById(id).map(User::fullName).orElse(""));
    }
}
