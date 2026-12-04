package com.shu.gateway.logging;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import com.shu.gateway.config.GatewayProperties;
import com.shu.gateway.persistence.entity.GatewayAccessLog;
import com.shu.gateway.persistence.mapper.GatewayAccessLogMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class AccessLogCollector {

    private final AccessLogQueue queue;
    private final GatewayAccessLogMapper accessLogMapper;
    private final int batchSize;
    private final long flushIntervalMs;

    private volatile boolean running;
    private Thread worker;

    public AccessLogCollector(AccessLogQueue queue,
                              GatewayAccessLogMapper accessLogMapper,
                              GatewayProperties properties) {
        this.queue = queue;
        this.accessLogMapper = accessLogMapper;
        this.batchSize = Math.max(1, properties.getLogging().getBatchSize());
        this.flushIntervalMs = Math.max(50, properties.getLogging().getFlushIntervalMs());
    }

    @PostConstruct
    public void start() {
        running = true;
        worker = new Thread(this::runLoop, "access-log-writer");
        worker.setDaemon(true);
        worker.start();
    }

    private void runLoop() {
        while (running) {
            try {
                AccessLogEvent first = queue.poll(flushIntervalMs);
                if (first == null) {
                    continue;
                }
                List<AccessLogEvent> batch = new ArrayList<>(batchSize);
                batch.add(first);
                queue.drain(batch, batchSize - 1);
                writeBatch(batch);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void writeBatch(List<AccessLogEvent> events) {
        if (events.isEmpty()) {
            return;
        }
        List<GatewayAccessLog> entities = events.stream().map(this::toEntity).toList();
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                accessLogMapper.insertBatch(entities);
                return;
            } catch (RuntimeException e) {
                if (attempt == 2) {
                    log.error("Failed to persist {} access log records", entities.size(), e);
                    return;
                }
                try {
                    Thread.sleep(100);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    private GatewayAccessLog toEntity(AccessLogEvent event) {
        GatewayAccessLog entity = new GatewayAccessLog();
        entity.setTraceId(truncate(event.traceId(), 64));
        entity.setRouteId(event.routeId());
        entity.setApiKeyId(event.apiKeyId());
        entity.setMethod(truncate(event.method(), 10));
        entity.setRequestPath(truncate(event.requestPath(), 512));
        entity.setQueryString(truncate(event.queryString(), 1024));
        entity.setClientIp(truncate(event.clientIp(), 64));
        entity.setHttpStatus(event.httpStatus());
        entity.setUpstreamHttpStatus(event.upstreamHttpStatus());
        entity.setLatencyMs(event.latencyMs());
        entity.setUpstreamLatencyMs(event.upstreamLatencyMs());
        entity.setRequestBytes(event.requestBytes());
        entity.setResponseBytes(event.responseBytes());
        entity.setErrorMessage(truncate(event.errorMessage(), 256));
        entity.setCreatedAt(LocalDateTime.ofInstant(
                event.createdAt() == null ? java.time.Instant.now() : event.createdAt(),
                ZoneOffset.UTC));
        return entity;
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    @PreDestroy
    public void stop() {
        running = false;
        Thread thread = worker;
        if (thread != null) {
            thread.interrupt();
            try {
                thread.join(3_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        List<AccessLogEvent> remaining = new ArrayList<>();
        queue.drain(remaining);
        writeBatch(remaining);
    }
}
