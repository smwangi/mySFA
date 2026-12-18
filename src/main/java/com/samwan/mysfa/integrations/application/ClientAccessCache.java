package com.samwan.mysfa.integrations.application;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Each machine client's registration, keyed by its identity provider client id, so authenticating
 * a request does not query the database every time. Registry changes clear it when they commit.
 */
@Component
class ClientAccessCache {

    /** A registered client, by its mySFA id. */
    record Registration(UUID id, boolean active) {}

    private final Cache<String, Optional<Registration>> cache;

    ClientAccessCache(IntegrationsProperties properties) {
        this.cache = Caffeine.newBuilder().expireAfterWrite(properties.accessCacheTtl()).maximumSize(10_000).build();
    }

    Optional<Registration> get(String clientId, Function<String, Optional<Registration>> loader) {
        return cache.get(clientId, loader);
    }

    void evictAllAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cache.invalidateAll();
                }
            });
        } else {
            cache.invalidateAll();
        }
    }
}
