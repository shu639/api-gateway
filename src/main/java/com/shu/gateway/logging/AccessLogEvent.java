package com.shu.gateway.logging;

import java.time.Instant;

public record AccessLogEvent(
        String traceId,
        Long routeId,
        Long apiKeyId,
        String method,
        String requestPath,
        String queryString,
        String clientIp,
        int httpStatus,
        Integer upstreamHttpStatus,
        long latencyMs,
        Long upstreamLatencyMs,
        int requestBytes,
        int responseBytes,
        String errorMessage,
        Instant createdAt) {
}
