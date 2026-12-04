package com.shu.gateway.router;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

class RouteRegistryTest {

    @Test
    void startsEmptyAndNotLoaded() {
        RouteRegistry registry = new RouteRegistry();

        assertThat(registry.isLoaded()).isFalse();
        assertThat(registry.snapshot()).isEmpty();
        assertThat(registry.size()).isZero();
    }

    @Test
    void atomicallyReplacesSnapshot() {
        RouteRegistry registry = new RouteRegistry();
        RouteDefinition first = route(1, "/api/**");
        RouteDefinition second = route(2, "/admin/**");

        registry.refresh(List.of(first));

        assertThat(registry.isLoaded()).isTrue();
        assertThat(registry.snapshot()).containsExactly(first);

        registry.refresh(List.of(second));

        assertThat(registry.snapshot()).containsExactly(second);
        assertThat(registry.size()).isEqualTo(1);
    }

    @Test
    void snapshotIsImmutable() {
        RouteRegistry registry = new RouteRegistry();
        registry.refresh(List.of(route(1, "/api/**")));

        assertThatThrownBy(() -> registry.snapshot().add(route(2, "/admin/**")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    private static RouteDefinition route(long id, String path) {
        return new RouteDefinition(
                id, "route-" + id, path, RouteMethod.ALL, null, false,
                3000, 0, 0, 0, false, 20, 10, 50, 10000,
                List.of(Upstream.of("http://127.0.0.1:8081", 1)), true);
    }
}
