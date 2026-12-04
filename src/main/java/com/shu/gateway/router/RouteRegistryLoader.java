package com.shu.gateway.router;

import java.util.List;

import com.shu.gateway.persistence.RouteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RouteRegistryLoader {

    private final RouteRepository routeRepository;
    private final RouteRegistry routeRegistry;

    private volatile int lastLoadedCount = -1;

    @Order(Ordered.HIGHEST_PRECEDENCE)
    @EventListener(ApplicationReadyEvent.class)
    public void loadOnStartup() {
        reload();
    }

    public int reload() {
        List<RouteDefinition> routes = routeRepository.findAllDefinitions();
        routeRegistry.refresh(routes);
        int count = routes.size();
        if (count != lastLoadedCount) {
            log.info("Loaded {} route definitions into registry", count);
            lastLoadedCount = count;
        } else {
            log.debug("Route registry reloaded with {} definitions", count);
        }
        return count;
    }

    @Scheduled(
            fixedDelayString = "${gateway.route-refresh.interval-ms:30000}",
            initialDelayString = "${gateway.route-refresh.interval-ms:30000}")
    public void scheduledReload() {
        try {
            reload();
        } catch (RuntimeException e) {
            log.warn("Scheduled route reload failed: {}", e.getMessage());
        }
    }
}
