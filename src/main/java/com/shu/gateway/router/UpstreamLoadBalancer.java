package com.shu.gateway.router;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

@Component
public class UpstreamLoadBalancer {

    private final ConcurrentHashMap<String, RouteState> states = new ConcurrentHashMap<>();

    public Optional<Upstream> select(RouteDefinition route) {
        List<Upstream> upstreams = route.enabledUpstreams();
        if (upstreams.isEmpty()) {
            return Optional.empty();
        }
        RouteState state = states.compute(routeKey(route), (key, existing) ->
                existing == null || !existing.matches(upstreams) ? new RouteState(upstreams) : existing);
        return Optional.ofNullable(state.next());
    }

    public void remove(Long routeId) {
        if (routeId != null) {
            states.remove("id:" + routeId);
        }
    }

    private static String routeKey(RouteDefinition route) {
        return route.id() != null
                ? "id:" + route.id()
                : "route:" + route.pathPattern() + "#" + route.method();
    }

    static final class RouteState {

        private final List<Upstream> upstreams;
        private final int[] currentWeights;
        private final int totalWeight;

        RouteState(List<Upstream> upstreams) {
            this.upstreams = List.copyOf(upstreams);
            this.currentWeights = new int[upstreams.size()];
            this.totalWeight = upstreams.stream().mapToInt(Upstream::weight).sum();
        }

        boolean matches(List<Upstream> candidate) {
            return Objects.equals(upstreams, candidate);
        }

        synchronized Upstream next() {
            int bestIndex = -1;
            int bestWeight = Integer.MIN_VALUE;
            for (int i = 0; i < upstreams.size(); i++) {
                currentWeights[i] += upstreams.get(i).weight();
                if (currentWeights[i] > bestWeight) {
                    bestWeight = currentWeights[i];
                    bestIndex = i;
                }
            }
            if (bestIndex < 0) {
                return null;
            }
            currentWeights[bestIndex] -= totalWeight;
            return upstreams.get(bestIndex);
        }
    }
}
