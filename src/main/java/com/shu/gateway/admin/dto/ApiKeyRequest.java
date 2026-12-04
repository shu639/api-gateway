package com.shu.gateway.admin.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ApiKeyRequest(
        @NotBlank @Size(max = 64) String name,
        Boolean enabled,
        LocalDateTime expiresAt,
        @Min(0) @Max(100000) Integer rateLimitQps,
        @Min(0) @Max(100000) Integer rateLimitBurst) {
}
