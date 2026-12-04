package com.shu.gateway.admin.controller;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import com.shu.gateway.admin.dto.CircuitBreakerResponse;
import com.shu.gateway.circuitbreaker.CircuitBreaker;
import com.shu.gateway.circuitbreaker.CircuitBreakerRegistry;
import com.shu.gateway.common.ApiResponse;
import com.shu.gateway.router.RouteDefinition;
import com.shu.gateway.router.RouteRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/api/breakers")
@RequiredArgsConstructor
public class CircuitBreakerAdminController {

    private final CircuitBreakerRegistry breakerRegistry;
    private final RouteRegistry routeRegistry;

    @GetMapping
    public ApiResponse<List<CircuitBreakerResponse>> list() {
        return ApiResponse.ok(routeRegistry.snapshot().stream()
                .filter(RouteDefinition::circuitBreakerEnabled)
                .filter(route -> route.id() != null)
                .map(this::toResponse)
                .toList());
    }

    @PostMapping("/{routeId}/reset")
    public ApiResponse<CircuitBreakerResponse> reset(@PathVariable Long routeId) {
        RouteDefinition route = findRoute(routeId);
        if (!route.circuitBreakerEnabled()) {
            throw new IllegalArgumentException("Circuit breaker is not enabled for route " + routeId);
        }
        breakerRegistry.reset(routeId);
        return ApiResponse.ok(toResponse(route));
    }

    private RouteDefinition findRoute(Long routeId) {
        return routeRegistry.snapshot().stream()
                .filter(route -> Objects.equals(route.id(), routeId))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("Route not found: " + routeId));
    }

    private CircuitBreakerResponse toResponse(RouteDefinition route) {
        CircuitBreaker breaker = breakerRegistry.get(route);
        if (breaker == null) {
            return new CircuitBreakerResponse(route.id(), route.name(), "DISABLED",
                    0, 0, 0, 0, 0, 0);
        }
        CircuitBreaker.Snapshot snapshot = breaker.snapshot();
        return new CircuitBreakerResponse(
                route.id(),
                route.name(),
                snapshot.state().name(),
                snapshot.config().windowSize(),
                snapshot.config().minCalls(),
                snapshot.config().failureRate(),
                snapshot.totalCalls(),
                snapshot.failures(),
                snapshot.retryAfterMs());
    }
}
