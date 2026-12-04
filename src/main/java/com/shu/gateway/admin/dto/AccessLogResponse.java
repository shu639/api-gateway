package com.shu.gateway.admin.dto;

import java.time.LocalDateTime;

public record AccessLogResponse(
        Long id,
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
        LocalDateTime createdAt) {
}
