package com.shu.gateway.router;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class UpstreamLoadBalancerTest {

    private final UpstreamLoadBalancer loadBalancer = new UpstreamLoadBalancer();

    @Test
    void distributesRequestsAccordingToWeights() {
        RouteDefinition route = route(1, List.of(
                Upstream.of("http://upstream-a:8080", 1),
                Upstream.of("http://upstream-b:8080", 2)));

        int first = 0;
        int second = 0;
        for (int i = 0; i < 300; i++) {
            Upstream selected = loadBalancer.select(route).orElseThrow();
            if ("http://upstream-a:8080".equals(selected.url())) {
                first++;
            } else {
                second++;
            }
        }

        assertThat(first).isEqualTo(100);
        assertThat(second).isEqualTo(200);
    }

    @Test
    void returnsEmptyWhenNoEnabledUpstreams() {
        RouteDefinition route = route(1, List.of(
                new Upstream("http://upstream-a:8080", 1, false)));

        assertThat(loadBalancer.select(route)).isEmpty();
    }

    @Test
    void rebuildsStateWhenUpstreamsChange() {
        RouteDefinition first = route(1, List.of(Upstream.of("http://old:8080", 1)));
        assertThat(loadBalancer.select(first).orElseThrow().url())
                .isEqualTo("http://old:8080");

        RouteDefinition updated = route(1, List.of(Upstream.of("http://new:8080", 1)));

        assertThat(loadBalancer.select(updated).orElseThrow().url())
                .isEqualTo("http://new:8080");
    }

    @Test
    void ignoresDisabledUpstreams() {
        RouteDefinition route = route(1, List.of(
                new Upstream("http://disabled:8080", 1, false),
                Upstream.of("http://enabled:8080", 1)));

        for (int i = 0; i < 10; i++) {
            assertThat(loadBalancer.select(route).orElseThrow().url())
                    .isEqualTo("http://enabled:8080");
        }
    }

    private static RouteDefinition route(long id, List<Upstream> upstreams) {
        return new RouteDefinition(
                id, "route-" + id, "/test", RouteMethod.ALL, null, false,
                3000, 0, 0, 0, false, 20, 10, 50, 10000,
                upstreams, true);
    }
}
