package com.shu.gateway.router;

import java.util.List;

import com.shu.gateway.persistence.RouteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RouteRegistryLoader {

    private final RouteRepository routeRepository;
    private final RouteRegistry routeRegistry;

    @Order(Ordered.HIGHEST_PRECEDENCE)
    @EventListener(ApplicationReadyEvent.class)
    public void loadOnStartup() {
        reload();
    }

    public int reload() {
        List<RouteDefinition> routes = routeRepository.findAllDefinitions();
        routeRegistry.refresh(routes);
        log.info("Loaded {} route definitions into registry", routes.size());
        return routes.size();
    }
}
