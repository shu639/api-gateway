package com.shu.gateway.auth;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import com.shu.gateway.common.JsonUtils;
import com.shu.gateway.config.GatewayProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ApiKeyCache {

    private static final String KEY_PREFIX = "gw:apikey:";
    private static final String NEGATIVE_VALUE = "__none__";
    private static final Duration NEGATIVE_TTL = Duration.ofSeconds(30);

    private final StringRedisTemplate redisTemplate;
    private final GatewayProperties properties;

    public CacheEntry lookup(String keyHash) {
        try {
            String value = redisTemplate.opsForValue().get(redisKey(keyHash));
            if (value == null) {
                return CacheEntry.miss();
            }
            if (NEGATIVE_VALUE.equals(value)) {
                return CacheEntry.negative();
            }
            CachedApiKey cached = JsonUtils.fromBytes(
                    value.getBytes(StandardCharsets.UTF_8), CachedApiKey.class);
            return CacheEntry.hit(cached);
        } catch (RuntimeException e) {
            log.warn("API key cache lookup failed: {}", e.getMessage());
            return CacheEntry.miss();
        }
    }

    public void put(String keyHash, CachedApiKey key) {
        try {
            String value = new String(JsonUtils.toBytes(key), StandardCharsets.UTF_8);
            redisTemplate.opsForValue().set(
                    redisKey(keyHash),
                    value,
                    Duration.ofSeconds(properties.getAuth().getRedisCacheTtlSeconds()));
        } catch (RuntimeException e) {
            log.warn("API key cache write failed: {}", e.getMessage());
        }
    }

    public void putNegative(String keyHash) {
        try {
            redisTemplate.opsForValue().set(redisKey(keyHash), NEGATIVE_VALUE, NEGATIVE_TTL);
        } catch (RuntimeException e) {
            log.warn("API key negative cache write failed: {}", e.getMessage());
        }
    }

    public void invalidate(String keyHash) {
        try {
            redisTemplate.delete(redisKey(keyHash));
        } catch (RuntimeException e) {
            log.warn("API key cache invalidation failed: {}", e.getMessage());
        }
    }

    private static String redisKey(String keyHash) {
        return KEY_PREFIX + keyHash;
    }

    public record CacheEntry(Status status, CachedApiKey key) {

        public enum Status {
            MISS,
            NEGATIVE,
            HIT
        }

        static CacheEntry miss() {
            return new CacheEntry(Status.MISS, null);
        }

        static CacheEntry negative() {
            return new CacheEntry(Status.NEGATIVE, null);
        }

        static CacheEntry hit(CachedApiKey key) {
            return new CacheEntry(Status.HIT, key);
        }
    }
}
