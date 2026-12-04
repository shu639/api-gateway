package com.shu.gateway.persistence;

import java.util.List;
import java.util.Locale;

import com.shu.gateway.persistence.entity.GatewayRoute;
import com.shu.gateway.persistence.entity.GatewayUpstream;
import com.shu.gateway.router.RouteDefinition;
import com.shu.gateway.router.RouteMethod;
import com.shu.gateway.router.Upstream;
import org.springframework.stereotype.Component;

@Component
public class RouteConverter {

    public RouteDefinition toDefinition(GatewayRoute route, List<GatewayUpstream> upstreams) {
        List<Upstream> compiledUpstreams = upstreams == null
                ? List.of()
                : upstreams.stream()
                        .map(this::toUpstream)
                        .toList();

        return new RouteDefinition(
                route.getId(),
                route.getName(),
                route.getPathPattern(),
                parseMethod(route.getHttpMethod()),
                route.getStripPrefix(),
                Boolean.TRUE.equals(route.getAuthRequired()),
                valueOrDefault(route.getTimeoutMs(), 3000),
                valueOrDefault(route.getRetryCount(), 0),
                valueOrDefault(route.getRateLimitQps(), 0),
                valueOrDefault(route.getRateLimitBurst(), 0),
                Boolean.TRUE.equals(route.getCbEnabled()),
                valueOrDefault(route.getCbWindowSize(), 20),
                valueOrDefault(route.getCbMinCalls(), 10),
                valueOrDefault(route.getCbFailureRate(), 50),
                valueOrDefault(route.getCbOpenMs(), 10000),
                compiledUpstreams,
                Boolean.TRUE.equals(route.getEnabled()));
    }

    private Upstream toUpstream(GatewayUpstream upstream) {
        int weight = valueOrDefault(upstream.getWeight(), 1);
        if (weight < 1) {
            weight = 1;
        }
        return new Upstream(
                upstream.getUrl(),
                weight,
                Boolean.TRUE.equals(upstream.getEnabled()));
    }

    private static RouteMethod parseMethod(String httpMethod) {
        if (httpMethod == null || httpMethod.isBlank()) {
            return RouteMethod.ALL;
        }
        try {
            return RouteMethod.valueOf(httpMethod.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return RouteMethod.ALL;
        }
    }

    private static int valueOrDefault(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }
}
