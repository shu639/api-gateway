package com.shu.gateway.metrics;

public record RouteMetricsSnapshot(
        Long routeId,
        long minuteEpoch,
        long requests,
        long errors,
        double errorRate,
        double qps,
        long avgLatencyMs,
        long p50Ms,
        long p95Ms,
        long p99Ms) {
}
