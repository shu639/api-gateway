package com.shu.gateway.router;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

@Component
public class RouteMatcher {

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public Optional<RouteDefinition> match(String path, String method, List<RouteDefinition> routes) {
        for (RouteDefinition route : routes) {
            if (!route.enabled()) {
                continue;
            }
            if (!route.method().matches(method)) {
                continue;
            }
            if (pathMatcher.match(route.pathPattern(), path)) {
                return Optional.of(route);
            }
        }
        return Optional.empty();
    }
}
