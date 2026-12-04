package com.shu.gateway.router;

import java.util.List;

public record RouteDefinition(
        Long id,
        String name,
        String pathPattern,
        RouteMethod method,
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
        List<Upstream> upstreams,
        boolean enabled) {

    public RouteDefinition {
        if (pathPattern == null || pathPattern.isBlank() || !pathPattern.startsWith("/")) {
            throw new IllegalArgumentException("Route path must start with '/'");
        }
        if (method == null) {
            method = RouteMethod.ALL;
        }
        if (timeoutMs <= 0) {
            timeoutMs = 3000;
        }
        if (retryCount < 0) {
            retryCount = 0;
        }
        upstreams = upstreams == null ? List.of() : List.copyOf(upstreams);
    }

    public List<Upstream> enabledUpstreams() {
        return upstreams.stream().filter(Upstream::enabled).toList();
    }
}
