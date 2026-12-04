package com.shu.gateway.admin.service;

import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.shu.gateway.admin.dto.MetricsOverviewResponse;
import com.shu.gateway.admin.dto.RouteMetricsResponse;
import com.shu.gateway.metrics.MetricsCollector;
import com.shu.gateway.metrics.RouteMetricsSnapshot;
import com.shu.gateway.router.RouteDefinition;
import com.shu.gateway.router.RouteRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MetricsQueryService {

    private final MetricsCollector metricsCollector;
    private final RouteRegistry routeRegistry;

    public MetricsOverviewResponse overview() {
        RouteMetricsSnapshot snapshot = metricsCollector.overview();
        long activeRoutes = routeRegistry.snapshot().stream()
                .filter(RouteDefinition::enabled)
                .count();
        return new MetricsOverviewResponse(
                snapshot.qps(),
                snapshot.requests(),
                snapshot.errors(),
                snapshot.errorRate(),
                snapshot.avgLatencyMs(),
                snapshot.p50Ms(),
                snapshot.p95Ms(),
                snapshot.p99Ms(),
                activeRoutes,
                ManagementFactory.getRuntimeMXBean().getUptime() / 1_000,
                Instant.now());
    }

    public List<RouteMetricsResponse> routes() {
        Map<Long, String> names = routeRegistry.snapshot().stream()
                .filter(route -> route.id() != null)
                .collect(Collectors.toMap(RouteDefinition::id, RouteDefinition::name));

        return metricsCollector.currentRoutes().stream()
                .sorted(Comparator.comparingLong(RouteMetricsSnapshot::requests).reversed())
                .map(snapshot -> new RouteMetricsResponse(
                        snapshot.routeId(),
                        names.getOrDefault(snapshot.routeId(),
                                "route-" + snapshot.routeId()),
                        snapshot.qps(),
                        snapshot.requests(),
                        snapshot.errors(),
                        snapshot.errorRate(),
                        snapshot.avgLatencyMs(),
                        snapshot.p50Ms(),
                        snapshot.p95Ms(),
                        snapshot.p99Ms()))
                .toList();
    }
}
