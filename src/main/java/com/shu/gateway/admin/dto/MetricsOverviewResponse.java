package com.shu.gateway.admin.dto;

import java.time.Instant;

public record MetricsOverviewResponse(
        double qps,
        long requests,
        long errors,
        double errorRate,
        long avgLatencyMs,
        long p50Ms,
        long p95Ms,
        long p99Ms,
        long activeRoutes,
        long uptimeSeconds,
        Instant timestamp) {
}
