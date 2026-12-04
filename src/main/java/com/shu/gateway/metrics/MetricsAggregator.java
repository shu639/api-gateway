package com.shu.gateway.metrics;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shu.gateway.config.GatewayProperties;
import com.shu.gateway.persistence.entity.GatewayAccessLog;
import com.shu.gateway.persistence.entity.GatewayMetricsMinute;
import com.shu.gateway.persistence.mapper.GatewayAccessLogMapper;
import com.shu.gateway.persistence.mapper.GatewayMetricsMinuteMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class MetricsAggregator {

    private final MetricsCollector metricsCollector;
    private final GatewayMetricsMinuteMapper metricsMinuteMapper;
    private final GatewayAccessLogMapper accessLogMapper;
    private final GatewayProperties properties;

    @Scheduled(fixedDelay = 10_000)
    public void aggregateCompletedMinutes() {
        List<CompletedMetric> completed = metricsCollector.drainCompleted();
        for (CompletedMetric metric : completed) {
            RouteMetricsSnapshot snapshot = metric.snapshot();
            GatewayMetricsMinute entity = new GatewayMetricsMinute();
            entity.setRouteId(metric.routeId());
            entity.setMinuteStart(LocalDateTime.ofInstant(
                    Instant.ofEpochSecond(snapshot.minuteEpoch() * 60), ZoneOffset.UTC));
            entity.setRequestCount(snapshot.requests());
            entity.setErrorCount(snapshot.errors());
            entity.setQps(snapshot.qps());
            entity.setAvgLatencyMs(snapshot.avgLatencyMs());
            entity.setP50Ms(snapshot.p50Ms());
            entity.setP95Ms(snapshot.p95Ms());
            entity.setP99Ms(snapshot.p99Ms());
            try {
                metricsMinuteMapper.upsert(entity);
            } catch (RuntimeException e) {
                log.error("Failed to persist minute metrics for route {} at {}",
                        metric.routeId(), entity.getMinuteStart(), e);
            }
        }
        if (!completed.isEmpty()) {
            log.debug("Persisted {} completed minute metrics", completed.size());
        }
    }

    @Scheduled(cron = "0 30 3 * * *")
    public void cleanupExpiredData() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime logCutoff = now.minusDays(
                Math.max(1, properties.getMetrics().getLogRetentionDays()));
        LocalDateTime metricsCutoff = now.minusDays(
                Math.max(1, properties.getMetrics().getMetricsRetentionDays()));

        int deletedLogs = accessLogMapper.delete(Wrappers.<GatewayAccessLog>lambdaQuery()
                .lt(GatewayAccessLog::getCreatedAt, logCutoff));
        int deletedMetrics = metricsMinuteMapper.delete(Wrappers.<GatewayMetricsMinute>lambdaQuery()
                .lt(GatewayMetricsMinute::getMinuteStart, metricsCutoff));

        log.info("Retention cleanup removed {} access logs and {} metric rows",
                deletedLogs, deletedMetrics);
    }
}
