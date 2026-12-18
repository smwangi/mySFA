package com.samwan.mysfa.integrations.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code mysfa.integrations.*}.
 *
 * @param accessCacheTtl how long a client's registration is trusted before it is read again
 * @param webhooks       outbound webhook delivery
 */
@ConfigurationProperties("mysfa.integrations")
public record IntegrationsProperties(Duration accessCacheTtl, Webhooks webhooks) {

    public IntegrationsProperties {
        accessCacheTtl = accessCacheTtl == null ? Duration.ofSeconds(60) : accessCacheTtl;
        webhooks = webhooks == null ? new Webhooks(0, null, null, 0, null, null, false, false, null, null) : webhooks;
    }

    /**
     * @param maxAttempts           tries before a delivery is given up on
     * @param retryBackoff          wait after the first failure; each later wait is 4x longer
     * @param maxBackoff            the longest wait between tries
     * @param batchSize             deliveries sent per dispatcher run
     * @param connectTimeout        to open a connection to a receiver
     * @param responseTimeout       for the receiver to answer
     * @param allowHttp             accept plain http:// receivers (development only)
     * @param allowPrivateNetworks  accept receivers on loopback and private addresses (development only)
     * @param secretRotationOverlap how long the previous secret keeps signing after a rotation
     * @param retention             how long finished deliveries and their attempts are kept
     */
    public record Webhooks(int maxAttempts, Duration retryBackoff, Duration maxBackoff, int batchSize,
            Duration connectTimeout, Duration responseTimeout, boolean allowHttp, boolean allowPrivateNetworks,
            Duration secretRotationOverlap, Duration retention) {

        public Webhooks {
            maxAttempts = maxAttempts < 1 ? 8 : maxAttempts;
            retryBackoff = retryBackoff == null ? Duration.ofMinutes(1) : retryBackoff;
            maxBackoff = maxBackoff == null ? Duration.ofHours(12) : maxBackoff;
            batchSize = batchSize < 1 ? 20 : batchSize;
            connectTimeout = connectTimeout == null ? Duration.ofSeconds(5) : connectTimeout;
            responseTimeout = responseTimeout == null ? Duration.ofSeconds(10) : responseTimeout;
            secretRotationOverlap = secretRotationOverlap == null ? Duration.ofHours(24) : secretRotationOverlap;
            retention = retention == null ? Duration.ofDays(30) : retention;
        }
    }
}
