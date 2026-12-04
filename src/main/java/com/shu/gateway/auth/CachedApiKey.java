package com.shu.gateway.auth;

import java.time.LocalDateTime;

public record CachedApiKey(
        Long id,
        String name,
        String keyPrefix,
        boolean enabled,
        LocalDateTime expiresAt,
        int rateLimitQps,
        int rateLimitBurst) {
}
