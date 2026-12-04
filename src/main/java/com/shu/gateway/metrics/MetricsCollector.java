package com.shu.gateway.metrics;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.LongSupplier;

import org.HdrHistogram.ConcurrentHistogram;
import org.springframework.stereotype.Component;

@Component
public class MetricsCollector {

    public static final long GLOBAL_ROUTE_ID = 0L;

    private static final long MINUTE_MILLIS = 60_000L;
    private static final int QPS_WINDOW_SECONDS = 10;

    private final LongSupplier clock;
    private final ConcurrentHashMap<Long, RouteMetrics> metrics = new ConcurrentHashMap<>();

    public MetricsCollector() {
        this(System::currentTimeMillis);
    }

    MetricsCollector(LongSupplier clock) {
        this.clock = clock;
    }

    public void record(Long routeId, int status, long latencyMs) {
        long now = clock.getAsLong();
        long minute = now / MINUTE_MILLIS;
        long second = now / 1_000L;

        metrics.computeIfAbsent(GLOBAL_ROUTE_ID, ignored -> new RouteMetrics())
                .record(minute, second, status, latencyMs);
        if (routeId != null && routeId != GLOBAL_ROUTE_ID) {
            metrics.computeIfAbsent(routeId, ignored -> new RouteMetrics())
                    .record(minute, second, status, latencyMs);
        }
    }

    public RouteMetricsSnapshot overview() {
        return metrics.computeIfAbsent(GLOBAL_ROUTE_ID, ignored -> new RouteMetrics())
                .snapshot(GLOBAL_ROUTE_ID, clock.getAsLong());
    }

    public List<RouteMetricsSnapshot> currentRoutes() {
        long now = clock.getAsLong();
        List<RouteMetricsSnapshot> snapshots = new ArrayList<>();
        metrics.forEach((routeId, routeMetrics) -> {
            if (routeId != GLOBAL_ROUTE_ID) {
                snapshots.add(routeMetrics.snapshot(routeId, now));
            }
        });
        return snapshots;
    }

    public List<CompletedMetric> drainCompleted() {
        long currentMinute = clock.getAsLong() / MINUTE_MILLIS;
        List<CompletedMetric> completed = new ArrayList<>();
        metrics.forEach((routeId, routeMetrics) ->
                completed.addAll(routeMetrics.drainCompleted(routeId, currentMinute)));
        return completed;
    }

    public void reset() {
        metrics.clear();
    }

    private static final class RouteMetrics {

        private final ConcurrentHashMap<Long, MinuteBucket> minutes = new ConcurrentHashMap<>();
        private final ConcurrentHashMap<Long, LongAdder> seconds = new ConcurrentHashMap<>();

        void record(long minute, long second, int status, long latencyMs) {
            minutes.computeIfAbsent(minute, ignored -> new MinuteBucket())
                    .record(status, latencyMs);
            seconds.computeIfAbsent(second, ignored -> new LongAdder()).increment();
            if (seconds.size() > 180) {
                long cutoff = second - 120;
                seconds.keySet().removeIf(value -> value < cutoff);
            }
        }

        RouteMetricsSnapshot snapshot(Long routeId, long nowMillis) {
            long minute = nowMillis / MINUTE_MILLIS;
            long second = nowMillis / 1_000L;
            MinuteBucket bucket = minutes.get(minute);
            double qps = qps(second);
            if (bucket == null) {
                return new RouteMetricsSnapshot(routeId, minute, 0, 0, 0, qps, 0, 0, 0, 0);
            }
            return bucket.snapshot(routeId, minute, qps);
        }

        List<CompletedMetric> drainCompleted(Long routeId, long currentMinute) {
            List<CompletedMetric> completed = new ArrayList<>();
            for (Long minute : new ArrayList<>(minutes.keySet())) {
                if (minute >= currentMinute) {
                    continue;
                }
                MinuteBucket bucket = minutes.remove(minute);
                if (bucket != null) {
                    completed.add(new CompletedMetric(routeId,
                            bucket.snapshot(routeId, minute, bucket.requests.sum() / 60.0)));
                }
            }
            return completed;
        }

        private double qps(long currentSecond) {
            long total = 0;
            for (long second = currentSecond - QPS_WINDOW_SECONDS + 1;
                 second <= currentSecond; second++) {
                LongAdder counter = seconds.get(second);
                if (counter != null) {
                    total += counter.sum();
                }
            }
            return total / (double) QPS_WINDOW_SECONDS;
        }
    }

    private static final class MinuteBucket {

        private final LongAdder requests = new LongAdder();
        private final LongAdder errors = new LongAdder();
        private final LongAdder totalLatency = new LongAdder();
        private final ConcurrentHistogram histogram =
                new ConcurrentHistogram(1, 60_000, 3);

        void record(int status, long latencyMs) {
            requests.increment();
            if (status >= 500) {
                errors.increment();
            }
            totalLatency.add(latencyMs);
            histogram.recordValue(Math.min(60_000, Math.max(1, latencyMs)));
        }

        RouteMetricsSnapshot snapshot(Long routeId, long minute, double qps) {
            long count = requests.sum();
            long errorCount = errors.sum();
            long total = totalLatency.sum();
            return new RouteMetricsSnapshot(
                    routeId,
                    minute,
                    count,
                    errorCount,
                    count == 0 ? 0 : (double) errorCount / count,
                    qps,
                    count == 0 ? 0 : total / count,
                    percentile(50),
                    percentile(95),
                    percentile(99));
        }

        private long percentile(double percentile) {
            if (histogram.getTotalCount() == 0) {
                return 0;
            }
            return histogram.getValueAtPercentile(percentile);
        }
    }
}
