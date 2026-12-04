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

    public AuthResult authenticate(String plaintextKey) {
        if (plaintextKey == null || plaintextKey.isBlank()) {
            return AuthResult.failure(ErrorCode.AUTH_MISSING);
        }

        String hash = ApiKeyGenerator.hash(plaintextKey);
        GatewayApiKey key = apiKeyMapper.selectOne(Wrappers.<GatewayApiKey>lambdaQuery()
                .eq(GatewayApiKey::getKeyHash, hash)
                .last("LIMIT 1"));
        if (key == null) {
            return AuthResult.failure(ErrorCode.AUTH_INVALID);
        }
        if (!Boolean.TRUE.equals(key.getEnabled())) {
            return AuthResult.failure(ErrorCode.AUTH_EXPIRED);
        }
        if (key.getExpiresAt() != null && key.getExpiresAt().isBefore(LocalDateTime.now())) {
            return AuthResult.failure(ErrorCode.AUTH_EXPIRED);
        }

        return AuthResult.success(new ApiKeyPrincipal(
                key.getId(),
                key.getName(),
                key.getKeyPrefix(),
                valueOrDefault(key.getRateLimitQps(), 0),
                valueOrDefault(key.getRateLimitBurst(), 0)));
    }

    private static int valueOrDefault(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }
}
