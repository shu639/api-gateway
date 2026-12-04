package com.shu.gateway.router;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Slf4j
@Service
@RequiredArgsConstructor
public class RouteRefreshService {

    private final RouteRegistryLoader routeRegistryLoader;
    private final RouteRefreshPublisher routeRefreshPublisher;

    public void refreshAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    safeReload();
                }
            });
        } else {
            safeReload();
        }
    }

    private void safeReload() {
        try {
            routeRegistryLoader.reload();
        } catch (RuntimeException e) {
            log.error("Failed to refresh route registry after commit", e);
        }
        routeRefreshPublisher.publish();
    }
}
