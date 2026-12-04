package com.shu.gateway.admin.service;

import java.util.List;
import java.util.NoSuchElementException;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shu.gateway.admin.dto.ApiKeyCreateResponse;
import com.shu.gateway.admin.dto.ApiKeyRequest;
import com.shu.gateway.admin.dto.ApiKeyResponse;
import com.shu.gateway.auth.ApiKeyCacheInvalidator;
import com.shu.gateway.auth.ApiKeyGenerator;
import com.shu.gateway.persistence.entity.GatewayApiKey;
import com.shu.gateway.persistence.mapper.GatewayApiKeyMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ApiKeyAdminService {

    private final GatewayApiKeyMapper apiKeyMapper;
    private final ApiKeyGenerator apiKeyGenerator;
    private final ApiKeyCacheInvalidator apiKeyCacheInvalidator;

    public List<ApiKeyResponse> list() {
        return apiKeyMapper.selectList(Wrappers.<GatewayApiKey>lambdaQuery()
                        .orderByDesc(GatewayApiKey::getId))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public ApiKeyResponse get(Long id) {
        return toResponse(requireKey(id));
    }

    @Transactional
    public ApiKeyCreateResponse create(ApiKeyRequest request) {
        ApiKeyGenerator.GeneratedKey generated = apiKeyGenerator.generate();
        GatewayApiKey key = new GatewayApiKey();
        key.setKeyHash(generated.hash());
        key.setKeyPrefix(generated.prefix());
        apply(key, request, true);
        apiKeyMapper.insert(key);
        apiKeyCacheInvalidator.invalidateAfterCommit(generated.hash());
        return toCreateResponse(key, generated.plaintext());
    }

    @Transactional
    public ApiKeyResponse update(Long id, ApiKeyRequest request) {
        GatewayApiKey key = requireKey(id);
        apply(key, request, false);
        key.setUpdatedAt(null);
        apiKeyMapper.updateById(key);
        apiKeyCacheInvalidator.invalidateAfterCommit(key.getKeyHash());
        return toResponse(requireKey(id));
    }

    @Transactional
    public void delete(Long id) {
        GatewayApiKey key = requireKey(id);
        String keyHash = key.getKeyHash();
        apiKeyMapper.deleteById(id);
        apiKeyCacheInvalidator.invalidateAfterCommit(keyHash);
    }

    @Transactional
    public ApiKeyResponse setEnabled(Long id, boolean enabled) {
        GatewayApiKey key = requireKey(id);
        key.setEnabled(enabled);
        key.setUpdatedAt(null);
        apiKeyMapper.updateById(key);
        apiKeyCacheInvalidator.invalidateAfterCommit(key.getKeyHash());
        return toResponse(requireKey(id));
    }

    private void apply(GatewayApiKey key, ApiKeyRequest request, boolean creating) {
        key.setName(request.name().trim());
        if (request.enabled() != null) {
            key.setEnabled(request.enabled());
        } else if (creating) {
            key.setEnabled(true);
        }
        key.setExpiresAt(request.expiresAt());

        int qps = valueOrDefault(request.rateLimitQps(), 0);
        int burst = valueOrDefault(request.rateLimitBurst(), 0);
        if (qps <= 0) {
            burst = 0;
        } else if (burst <= 0) {
            burst = qps;
        }
        key.setRateLimitQps(qps);
        key.setRateLimitBurst(burst);
    }

    private GatewayApiKey requireKey(Long id) {
        GatewayApiKey key = apiKeyMapper.selectById(id);
        if (key == null) {
            throw new NoSuchElementException("API key not found: " + id);
        }
        return key;
    }

    private ApiKeyResponse toResponse(GatewayApiKey key) {
        return new ApiKeyResponse(
                key.getId(),
                key.getKeyPrefix(),
                key.getName(),
                Boolean.TRUE.equals(key.getEnabled()),
                key.getExpiresAt(),
                valueOrDefault(key.getRateLimitQps(), 0),
                valueOrDefault(key.getRateLimitBurst(), 0),
                key.getCreatedAt(),
                key.getUpdatedAt());
    }

    private ApiKeyCreateResponse toCreateResponse(GatewayApiKey key, String plaintextKey) {
        return new ApiKeyCreateResponse(
                key.getId(),
                key.getKeyPrefix(),
                key.getName(),
                Boolean.TRUE.equals(key.getEnabled()),
                key.getExpiresAt(),
                valueOrDefault(key.getRateLimitQps(), 0),
                valueOrDefault(key.getRateLimitBurst(), 0),
                key.getCreatedAt(),
                key.getUpdatedAt(),
                plaintextKey);
    }

    private static int valueOrDefault(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }
}
