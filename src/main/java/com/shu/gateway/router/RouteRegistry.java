package com.shu.gateway.router;

import java.util.List;

import org.springframework.stereotype.Component;

@Component
public class RouteRegistry {

    private volatile List<RouteDefinition> routes = List.of();
    private volatile boolean loaded;

    public void refresh(List<RouteDefinition> newRoutes) {
        this.routes = List.copyOf(newRoutes);
        this.loaded = true;
    }

    public List<RouteDefinition> snapshot() {
        return routes;
    }

    public int size() {
        return routes.size();
    }

    public boolean isLoaded() {
        return loaded;
    }
}
