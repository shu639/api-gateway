package com.shu.gateway.admin.dto;

public record RouteMetricsResponse(
        Long routeId,
        String routeName,
        double qps,
        long requests,
        long errors,
        double errorRate,
        long avgLatencyMs,
        long p50Ms,
        long p95Ms,
        long p99Ms) {
}
