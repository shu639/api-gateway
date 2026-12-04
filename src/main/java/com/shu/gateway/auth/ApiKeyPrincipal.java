package com.shu.gateway.auth;

public record ApiKeyPrincipal(
        Long id,
        String name,
        String keyPrefix,
        int rateLimitQps,
        int rateLimitBurst) {
}
