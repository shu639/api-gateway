package com.shu.gateway.admin.dto;

public record CircuitBreakerResponse(
        Long routeId,
        String routeName,
        String state,
        int windowSize,
        int minCalls,
        int failureRateThreshold,
        int totalCalls,
        int failures,
        long retryAfterMs) {
}
