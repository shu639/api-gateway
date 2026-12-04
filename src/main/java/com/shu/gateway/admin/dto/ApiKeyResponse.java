package com.shu.gateway.admin.dto;

import java.time.LocalDateTime;

public record ApiKeyResponse(
        Long id,
        String keyPrefix,
        String name,
        boolean enabled,
        LocalDateTime expiresAt,
        int rateLimitQps,
        int rateLimitBurst,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
