package com.samwan.mysfa.shared.api.idempotency;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code mysfa.api.idempotency.*}
 *
 * @param ttl how long a key and its stored response are kept (default 24 hours)
 */
@ConfigurationProperties("mysfa.api.idempotency")
public record IdempotencyProperties(Duration ttl) {

    public IdempotencyProperties {
        ttl = ttl == null ? Duration.ofHours(24) : ttl;
    }
}
