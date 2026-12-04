package com.shu.gateway.metrics;

public record CompletedMetric(
        Long routeId,
        RouteMetricsSnapshot snapshot) {
}
