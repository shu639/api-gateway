package com.shu.gateway.router;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RouteRefreshPublisher {

    public static final String CHANNEL = "gw:route:refresh";

    private final StringRedisTemplate redisTemplate;

    public void publish() {
        try {
            redisTemplate.convertAndSend(CHANNEL, "reload");
        } catch (RuntimeException e) {
            log.warn("Failed to publish route refresh event: {}", e.getMessage());
        }
    }
}
