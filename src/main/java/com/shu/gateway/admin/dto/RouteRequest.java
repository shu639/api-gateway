package com.shu.gateway.admin.dto;

import java.util.List;

import com.shu.gateway.router.RouteMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RouteRequest(
        @NotBlank @Size(max = 64) String name,
        @NotBlank @Size(max = 255) @Pattern(regexp = "^/.*", message = "must start with '/'") String pathPattern,
        @NotNull RouteMethod method,
        @Size(max = 255) String stripPrefix,
        Boolean authRequired,
        @Min(100) @Max(60000) Integer timeoutMs,
        @Min(0) @Max(3) Integer retryCount,
        @Min(0) @Max(100000) Integer rateLimitQps,
        @Min(0) @Max(100000) Integer rateLimitBurst,
        Boolean circuitBreakerEnabled,
        @Min(1) @Max(1000) Integer circuitBreakerWindowSize,
        @Min(1) @Max(10000) Integer circuitBreakerMinCalls,
        @Min(1) @Max(100) Integer circuitBreakerFailureRate,
        @Min(100) @Max(600000) Integer circuitBreakerOpenMs,
        @NotEmpty @Valid List<UpstreamRequest> upstreams,
        Boolean enabled) {

    public record UpstreamRequest(
            @NotBlank @Size(max = 512) String url,
            @Min(1) @Max(100) Integer weight,
            Boolean enabled) {
    }
}
