package com.shu.gateway.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class ApiKeyCacheInvalidator {

    private final ApiKeyCache apiKeyCache;

    public void invalidateAfterCommit(String keyHash) {
        if (keyHash == null || keyHash.isBlank()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    apiKeyCache.invalidate(keyHash);
                }
            });
        } else {
            apiKeyCache.invalidate(keyHash);
        }
    }
}
