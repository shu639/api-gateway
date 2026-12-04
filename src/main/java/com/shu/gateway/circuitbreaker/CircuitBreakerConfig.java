package com.shu.gateway.circuitbreaker;

import com.shu.gateway.router.RouteDefinition;

public record CircuitBreakerConfig(
        int windowSize,
        int minCalls,
        int failureRate,
        long openMs) {

    public CircuitBreakerConfig {
        if (windowSize < 1) {
            windowSize = 1;
        }
        if (minCalls < 1) {
            minCalls = 1;
        }
        if (minCalls > windowSize) {
            minCalls = windowSize;
        }
        if (failureRate < 1) {
            failureRate = 1;
        }
        if (failureRate > 100) {
            failureRate = 100;
        }
        if (openMs < 100) {
            openMs = 100;
        }
    }

    public static CircuitBreakerConfig from(RouteDefinition route) {
        return new CircuitBreakerConfig(
                route.circuitBreakerWindowSize(),
                route.circuitBreakerMinCalls(),
                route.circuitBreakerFailureRate(),
                route.circuitBreakerOpenMs());
    }

    public String signature() {
        return windowSize + ":" + minCalls + ":" + failureRate + ":" + openMs;
    }
}
