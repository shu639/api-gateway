package com.shu.gateway.ratelimit;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.shu.gateway.auth.ApiKeyPrincipal;
import com.shu.gateway.config.GatewayProperties;
import com.shu.gateway.router.RouteDefinition;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class RateLimitService {

    private static final String KEY_PREFIX = "gw:rl:";

    private final StringRedisTemplate redisTemplate;
    private final GatewayProperties properties;
    private final DefaultRedisScript<List> script;

    public RateLimitService(StringRedisTemplate redisTemplate, GatewayProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
        this.script = loadScript();
    }

    public RateLimitResult check(RouteDefinition route,
                                 ApiKeyPrincipal principal,
                                 String clientIp) {
        Policy policy = resolvePolicy(route, principal);
        if (policy == null) {
            return RateLimitResult.unlimited();
        }

        String subject = principal != null
                ? "key:" + principal.id()
                : "ip:" + (clientIp == null ? "unknown" : clientIp);
        String routeKey = route.id() == null ? route.pathPattern() : route.id().toString();
        String bucketKey = KEY_PREFIX + routeKey + ":" + subject;

        try {
            List<?> result = redisTemplate.execute(
                    script,
                    List.of(bucketKey),
                    String.valueOf(policy.qps()),
                    String.valueOf(policy.burst()),
                    "1");
            if (result == null || result.size() < 3) {
                return fallback();
            }
            boolean allowed = ((Number) result.get(0)).longValue() == 1L;
            long remaining = ((Number) result.get(1)).longValue();
            long retryAfterMs = ((Number) result.get(2)).longValue();
            return allowed
                    ? RateLimitResult.allowed(policy.burst(), remaining)
                    : RateLimitResult.denied(policy.burst(), retryAfterMs);
        } catch (RuntimeException e) {
            log.warn("Rate limit check failed: {}", e.getMessage());
            return fallback();
        }
    }

    private RateLimitResult fallback() {
        if (properties.getRateLimit().isFailOpen()) {
            return RateLimitResult.unlimited();
        }
        throw new RateLimitUnavailableException("Rate limiter is unavailable",
                new IllegalStateException("Redis rate limit failure"));
    }

    private static Policy resolvePolicy(RouteDefinition route, ApiKeyPrincipal principal) {
        if (principal != null && principal.rateLimitQps() > 0) {
            int burst = principal.rateLimitBurst() > 0
                    ? principal.rateLimitBurst()
                    : principal.rateLimitQps();
            return new Policy(principal.rateLimitQps(), burst);
        }
        if (route.rateLimitQps() > 0) {
            int burst = route.rateLimitBurst() > 0
                    ? route.rateLimitBurst()
                    : route.rateLimitQps();
            return new Policy(route.rateLimitQps(), burst);
        }
        return null;
    }

    private static DefaultRedisScript<List> loadScript() {
        ClassPathResource resource = new ClassPathResource("lua/token_bucket.lua");
        try (InputStream input = resource.getInputStream()) {
            String text = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            return new DefaultRedisScript<>(text, List.class);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load token bucket script", e);
        }
    }

    private record Policy(int qps, int burst) {
    }
}
