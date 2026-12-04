package com.shu.gateway.auth;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.shu.gateway.common.JsonUtils;
import com.shu.gateway.config.GatewayProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class ApiKeyCache {

    public static final String INVALIDATION_CHANNEL = "gw:apikey:invalidate";

    private static final String KEY_PREFIX = "gw:apikey:";
    private static final String NEGATIVE_VALUE = "__none__";
    private static final Duration NEGATIVE_TTL = Duration.ofSeconds(30);

    private final StringRedisTemplate redisTemplate;
    private final GatewayProperties properties;
    private final Cache<String, Optional<CachedApiKey>> localCache;

    public ApiKeyCache(StringRedisTemplate redisTemplate, GatewayProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
        this.localCache = Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(Duration.ofSeconds(
                        properties.getAuth().getLocalCacheTtlSeconds()))
                .build();
    }

    public CacheEntry lookup(String keyHash) {
        Optional<CachedApiKey> local = localCache.getIfPresent(keyHash);
        if (local != null) {
            return local.map(CacheEntry::hit).orElseGet(CacheEntry::negative);
        }

        try {
            String value = redisTemplate.opsForValue().get(redisKey(keyHash));
            if (value == null) {
                return CacheEntry.miss();
            }
            if (NEGATIVE_VALUE.equals(value)) {
                localCache.put(keyHash, Optional.empty());
                return CacheEntry.negative();
            }
            CachedApiKey cached = JsonUtils.fromBytes(
                    value.getBytes(StandardCharsets.UTF_8), CachedApiKey.class);
            localCache.put(keyHash, Optional.of(cached));
            return CacheEntry.hit(cached);
        } catch (RuntimeException e) {
            log.warn("API key cache lookup failed: {}", e.getMessage());
            return CacheEntry.miss();
        }
    }

    public void put(String keyHash, CachedApiKey key) {
        localCache.put(keyHash, Optional.of(key));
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
        localCache.put(keyHash, Optional.empty());
        try {
            redisTemplate.opsForValue().set(redisKey(keyHash), NEGATIVE_VALUE, NEGATIVE_TTL);
        } catch (RuntimeException e) {
            log.warn("API key negative cache write failed: {}", e.getMessage());
        }
    }

    public void invalidate(String keyHash) {
        invalidateLocal(keyHash);
        try {
            redisTemplate.delete(redisKey(keyHash));
        } catch (RuntimeException e) {
            log.warn("API key cache invalidation failed: {}", e.getMessage());
        }
        try {
            redisTemplate.convertAndSend(INVALIDATION_CHANNEL, keyHash);
        } catch (RuntimeException e) {
            log.warn("API key cache invalidation publish failed: {}", e.getMessage());
        }
    }

    public void invalidateLocal(String keyHash) {
        localCache.invalidate(keyHash);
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
