package com.shu.gateway.router;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

@Component
public class RouteMatcher {

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public Optional<RouteDefinition> match(String path, String method, List<RouteDefinition> routes) {
        Comparator<String> patternComparator = pathMatcher.getPatternComparator(path);
        Comparator<RouteDefinition> routeComparator = Comparator
                .comparing(RouteDefinition::pathPattern, patternComparator)
                .thenComparingInt(route -> route.method() == RouteMethod.ALL ? 1 : 0);

        return routes.stream()
                .filter(RouteDefinition::enabled)
                .filter(route -> route.method().matches(method))
                .filter(route -> pathMatcher.match(route.pathPattern(), path))
                .min(routeComparator);
    }
}
