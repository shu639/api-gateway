package com.shu.gateway.ratelimit;

public record RateLimitResult(
        boolean limited,
        boolean allowed,
        int limit,
        long remaining,
        long retryAfterMs) {

    public static RateLimitResult unlimited() {
        return new RateLimitResult(false, true, 0, 0, 0);
    }

    public static RateLimitResult allowed(int limit, long remaining) {
        return new RateLimitResult(true, true, limit, remaining, 0);
    }

    public static RateLimitResult denied(int limit, long retryAfterMs) {
        return new RateLimitResult(true, false, limit, 0, retryAfterMs);
    }
}
