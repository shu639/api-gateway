package com.shu.gateway.auth;

import java.nio.charset.StandardCharsets;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ApiKeyInvalidationSubscriber implements MessageListener {

    private final ApiKeyCache apiKeyCache;

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String keyHash = new String(message.getBody(), StandardCharsets.UTF_8);
        if (keyHash.isBlank()) {
            return;
        }
        apiKeyCache.invalidateLocal(keyHash);
        log.debug("Invalidated local API key cache entry");
    }
}
