package com.shu.gateway.circuitbreaker;

import java.util.concurrent.ConcurrentHashMap;

import com.shu.gateway.router.RouteDefinition;
import org.springframework.stereotype.Component;

@Component
public class CircuitBreakerRegistry {

    private final ConcurrentHashMap<String, Entry> breakers = new ConcurrentHashMap<>();
    private final java.util.function.LongSupplier clock = System::currentTimeMillis;

    public CircuitBreaker get(RouteDefinition route) {
        if (!route.circuitBreakerEnabled()) {
            return null;
        }
        CircuitBreakerConfig config = CircuitBreakerConfig.from(route);
        String key = key(route);
        Entry entry = breakers.compute(key, (ignored, existing) -> {
            if (existing == null || !existing.breaker().snapshot().config().signature()
                    .equals(config.signature())) {
                return new Entry(new CircuitBreaker(config, clock));
            }
            return existing;
        });
        return entry.breaker();
    }

    public CircuitBreaker getByRouteId(Long routeId) {
        Entry entry = breakers.get("id:" + routeId);
        return entry == null ? null : entry.breaker();
    }

    public void reset(Long routeId) {
        Entry entry = breakers.get("id:" + routeId);
        if (entry != null) {
            entry.breaker().reset();
        }
    }

    public void remove(Long routeId) {
        breakers.remove("id:" + routeId);
    }

    private static String key(RouteDefinition route) {
        return route.id() != null
                ? "id:" + route.id()
                : "route:" + route.pathPattern() + "#" + route.method();
    }

    private record Entry(CircuitBreaker breaker) {
    }
}
