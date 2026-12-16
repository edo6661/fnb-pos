package com.kopinusa.pos.usecase;

import com.kopinusa.pos.domain.repository.HealthCheckRepository;
import org.springframework.stereotype.Service;

import java.time.ZoneId;
import java.time.ZonedDateTime;

@Service
public class HealthCheckUseCase {

    private static final ZoneId WIB_ZONE = ZoneId.of("Asia/Jakarta");

    private final HealthCheckRepository healthCheckRepository;

    public HealthCheckUseCase(HealthCheckRepository healthCheckRepository) {
        this.healthCheckRepository = healthCheckRepository;
    }

    public HealthStatus check() {
        boolean dbUp = healthCheckRepository.isDatabaseHealthy();
        return new HealthStatus(
                dbUp ? "UP" : "DEGRADED",
                dbUp ? "UP" : "DOWN",
                WIB_ZONE.getId(),
                ZonedDateTime.now(WIB_ZONE).toOffsetDateTime().toString()
        );
    }

    public record HealthStatus(
            String status,
            String database,
            String timezone,
            String timestampWib
    ) {
    }
}
