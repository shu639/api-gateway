package com.shu.gateway.admin.dto;

import java.time.LocalDateTime;

public record MetricsHistoryResponse(
        LocalDateTime minuteStart,
        long requestCount,
        long errorCount,
        double qps,
        long avgLatencyMs,
        long p50Ms,
        long p95Ms,
        long p99Ms) {
}
