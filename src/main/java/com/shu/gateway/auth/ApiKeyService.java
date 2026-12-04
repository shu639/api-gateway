package com.shu.gateway.auth;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shu.gateway.common.ErrorCode;
import com.shu.gateway.persistence.entity.GatewayApiKey;
import com.shu.gateway.persistence.mapper.GatewayApiKeyMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ApiKeyService {

    private final GatewayApiKeyMapper apiKeyMapper;
    private final ApiKeyCache apiKeyCache;

    public AuthResult authenticate(String plaintextKey) {
        if (plaintextKey == null || plaintextKey.isBlank()) {
            return AuthResult.failure(ErrorCode.AUTH_MISSING);
        }

        String hash = ApiKeyGenerator.hash(plaintextKey);
        ApiKeyCache.CacheEntry cachedEntry = apiKeyCache.lookup(hash);
        if (cachedEntry.status() == ApiKeyCache.CacheEntry.Status.NEGATIVE) {
            return AuthResult.failure(ErrorCode.AUTH_INVALID);
        }
        if (cachedEntry.status() == ApiKeyCache.CacheEntry.Status.HIT) {
            return evaluate(cachedEntry.key());
        }

        GatewayApiKey key = apiKeyMapper.selectOne(Wrappers.<GatewayApiKey>lambdaQuery()
                .eq(GatewayApiKey::getKeyHash, hash)
                .last("LIMIT 1"));
        if (key == null) {
            apiKeyCache.putNegative(hash);
            return AuthResult.failure(ErrorCode.AUTH_INVALID);
        }

        CachedApiKey cached = toCached(key);
        apiKeyCache.put(hash, cached);
        return evaluate(cached);
    }

    private static AuthResult evaluate(CachedApiKey key) {
        if (!key.enabled()) {
            return AuthResult.failure(ErrorCode.AUTH_EXPIRED);
        }
        if (key.expiresAt() != null && key.expiresAt().isBefore(LocalDateTime.now())) {
            return AuthResult.failure(ErrorCode.AUTH_EXPIRED);
        }
        return AuthResult.success(new ApiKeyPrincipal(
                key.id(),
                key.name(),
                key.keyPrefix(),
                key.rateLimitQps(),
                key.rateLimitBurst()));
    }

    private static CachedApiKey toCached(GatewayApiKey key) {
        return new CachedApiKey(
                key.getId(),
                key.getName(),
                key.getKeyPrefix(),
                Boolean.TRUE.equals(key.getEnabled()),
                key.getExpiresAt(),
                valueOrDefault(key.getRateLimitQps(), 0),
                valueOrDefault(key.getRateLimitBurst(), 0));
    }

    private static int valueOrDefault(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }
}
