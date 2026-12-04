package com.shu.gateway.admin.dto;

import java.time.LocalDateTime;
import java.util.List;

public record RouteResponse(
        Long id,
        String name,
        String pathPattern,
        String method,
        String stripPrefix,
        boolean authRequired,
        int timeoutMs,
        int retryCount,
        int rateLimitQps,
        int rateLimitBurst,
        boolean circuitBreakerEnabled,
        int circuitBreakerWindowSize,
        int circuitBreakerMinCalls,
        int circuitBreakerFailureRate,
        int circuitBreakerOpenMs,
        List<UpstreamResponse> upstreams,
        boolean enabled,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public record UpstreamResponse(
            Long id,
            String url,
            int weight,
            boolean enabled) {
    }
}
