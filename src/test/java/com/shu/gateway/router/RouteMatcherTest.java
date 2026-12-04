package com.shu.gateway.router;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class RouteMatcherTest {

    private final RouteMatcher matcher = new RouteMatcher();

    @Test
    void prefersExactPathOverWildcard() {
        RouteDefinition exact = route(1, "/api/users", RouteMethod.GET, true);
        RouteDefinition wildcard = route(2, "/api/**", RouteMethod.ALL, true);

        assertThat(matcher.match("/api/users", "GET", List.of(wildcard, exact)))
                .get().extracting(RouteDefinition::id).isEqualTo(1L);
    }

    @Test
    void fallsBackToWildcardRoute() {
        RouteDefinition exact = route(1, "/api/users", RouteMethod.GET, true);
        RouteDefinition wildcard = route(2, "/api/**", RouteMethod.ALL, true);

        assertThat(matcher.match("/api/orders", "GET", List.of(exact, wildcard)))
                .get().extracting(RouteDefinition::id).isEqualTo(2L);
    }

    @Test
    void filtersByHttpMethod() {
        RouteDefinition getOnly = route(1, "/api/users", RouteMethod.GET, true);
        RouteDefinition allMethods = route(2, "/api/**", RouteMethod.ALL, true);

        assertThat(matcher.match("/api/users", "POST", List.of(getOnly, allMethods)))
                .get().extracting(RouteDefinition::id).isEqualTo(2L);
    }

    @Test
    void prefersExactMethodOverAllForSamePath() {
        RouteDefinition allMethods = route(1, "/api/users", RouteMethod.ALL, true);
        RouteDefinition getOnly = route(2, "/api/users", RouteMethod.GET, true);

        assertThat(matcher.match("/api/users", "GET", List.of(allMethods, getOnly)))
                .get().extracting(RouteDefinition::id).isEqualTo(2L);
    }

    @Test
    void skipsDisabledRoutes() {
        RouteDefinition disabled = route(1, "/api/users", RouteMethod.GET, false);
        RouteDefinition wildcard = route(2, "/api/**", RouteMethod.ALL, true);

        assertThat(matcher.match("/api/users", "GET", List.of(disabled, wildcard)))
                .get().extracting(RouteDefinition::id).isEqualTo(2L);
    }

    @Test
    void prefersLongerWildcardPattern() {
        RouteDefinition broad = route(1, "/api/**", RouteMethod.ALL, true);
        RouteDefinition narrow = route(2, "/api/users/**", RouteMethod.ALL, true);

        assertThat(matcher.match("/api/users/42", "GET", List.of(broad, narrow)))
                .get().extracting(RouteDefinition::id).isEqualTo(2L);
    }

    @Test
    void returnsEmptyWhenNothingMatches() {
        RouteDefinition exact = route(1, "/api/users", RouteMethod.GET, true);

        assertThat(matcher.match("/other", "GET", List.of(exact))).isEmpty();
    }

    private static RouteDefinition route(long id, String path, RouteMethod method, boolean enabled) {
        return new RouteDefinition(
                id,
                "route-" + id,
                path,
                method,
                null,
                false,
                3000,
                0,
                0,
                0,
                false,
                20,
                10,
                50,
                10000,
                List.of(Upstream.of("http://127.0.0.1:8081", 1)),
                enabled);
    }
}
