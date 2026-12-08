package com.samwan.mysfa.identity.application;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.Set;
import java.util.function.Function;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Each caller's access (active flag and group permissions), keyed by token subject, so that
 * authenticating a request does not query the database every time. Changes to users or groups
 * clear it once they commit; the time limit bounds staleness from any other source.
 */
@Component
class AccessCache {

    /** What a caller is granted. {@code authorities} are Spring Security authority names. */
    record Access(boolean active, Set<String> authorities) {
        static final Access NONE = new Access(true, Set.of());
    }

    private final Cache<String, Access> cache;

    AccessCache(@Value("${mysfa.identity.access-cache-ttl:60s}") Duration ttl) {
        this.cache = Caffeine.newBuilder().expireAfterWrite(ttl).maximumSize(10_000).build();
    }

    Access get(String subject, Function<String, Access> loader) {
        return cache.get(subject, loader);
    }

    /** Clears every entry after the current transaction commits (or now, outside a transaction). */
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
