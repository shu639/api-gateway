package com.shu.gateway.router;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RouteRefreshSubscriber implements MessageListener {

    private final RouteRegistryLoader routeRegistryLoader;

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            routeRegistryLoader.reload();
            log.info("Reloaded route registry after Redis refresh event");
        } catch (RuntimeException e) {
            log.error("Failed to reload routes after Redis refresh event", e);
        }
    }
}
