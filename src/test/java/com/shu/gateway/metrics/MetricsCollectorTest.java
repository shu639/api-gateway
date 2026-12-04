package com.shu.gateway.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

class MetricsCollectorTest {

    private final AtomicLong now = new AtomicLong(1_700_000_000_000L);
    private final MetricsCollector collector = new MetricsCollector(now::get);

    @Test
    void aggregatesRequestsAndComputesPercentiles() {
        collector.record(7L, 200, 10);
        collector.record(7L, 200, 20);
        collector.record(7L, 500, 30);
        collector.record(7L, 200, 40);

        RouteMetricsSnapshot global = collector.overview();
        assertThat(global.requests()).isEqualTo(4);
        assertThat(global.errors()).isEqualTo(1);
        assertThat(global.errorRate()).isEqualTo(0.25);
        assertThat(global.avgLatencyMs()).isEqualTo(25);
        assertThat(global.p95Ms()).isGreaterThanOrEqualTo(30);
        assertThat(global.qps()).isEqualTo(0.4);

        List<RouteMetricsSnapshot> routes = collector.currentRoutes();
        assertThat(routes).hasSize(1);
        assertThat(routes.getFirst().routeId()).isEqualTo(7L);
        assertThat(routes.getFirst().requests()).isEqualTo(4);

        now.addAndGet(10_000);
        assertThat(collector.overview().qps()).isZero();
    }

    @Test
    void drainsCompletedMinuteBuckets() {
        collector.record(7L, 200, 10);
        collector.record(7L, 200, 20);

        now.addAndGet(61_000);
        List<CompletedMetric> completed = collector.drainCompleted();

        assertThat(completed).hasSize(2);
        assertThat(completed).allSatisfy(metric -> {
            assertThat(metric.snapshot().requests()).isEqualTo(2);
            assertThat(metric.snapshot().qps()).isEqualTo(2.0 / 60.0);
        });
        assertThat(collector.drainCompleted()).isEmpty();
    }

    @Test
    void resetClearsAllMetrics() {
        collector.record(7L, 200, 10);
        collector.reset();

        assertThat(collector.overview().requests()).isZero();
        assertThat(collector.currentRoutes()).isEmpty();
    }
}
