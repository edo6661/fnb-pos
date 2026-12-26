package com.kopinusa.pos.delivery.http.dto.response;

import java.util.List;
import java.util.Map;

public record AiChatResponse(
        String answer,
        List<String> trace,
        String sql,
        ChartPayload chart,
        ActionCardPayload actionCard,
        boolean fallback,
        boolean backup
) {
    public record ChartSeries(
            String name,
            List<Number> data
    ) {
    }

    public record ChartPayload(
            String type,
            String title,
            List<String> labels,
            List<ChartSeries> series
    ) {
    }

    public record ActionCardPayload(
            String actionKey,
            String type,
            String label,
            String description,
            Map<String, Object> payload
    ) {
    }
}
