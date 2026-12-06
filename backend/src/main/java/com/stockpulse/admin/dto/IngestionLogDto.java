package com.stockpulse.admin.dto;

import java.time.Instant;

public record IngestionLogDto(
        String providerCode,
        String operation,
        String outcome,
        Integer latencyMs,
        String message,
        Instant createdAt
) {
}
