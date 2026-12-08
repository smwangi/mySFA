package com.samwan.mysfa.ai;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Per-user token bucket for the AI assistant: each model call costs compute (or money with a
 * hosted model), so one user cannot monopolise it.
 *
 * <p>Buckets live in memory, keyed by the token's subject. That is correct for a single instance
 * and bounded by the number of staff users. Running several instances needs a shared store
 * (Bucket4j has Redis and JDBC backends).
 */
@Component
public class AskRateLimiter {

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final int requestsPerMinute;

    public AskRateLimiter(@Value("${mysfa.assistant.rate-limit.requests-per-minute}") int requestsPerMinute) {
        this.requestsPerMinute = requestsPerMinute;
    }

    /** Takes one token for {@code subject}; the probe says whether it was allowed and when to retry. */
    public ConsumptionProbe tryConsume(String subject) {
        return buckets.computeIfAbsent(subject, s -> newBucket()).tryConsumeAndReturnRemaining(1);
    }

    private Bucket newBucket() {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(requestsPerMinute).refillGreedy(requestsPerMinute, Duration.ofMinutes(1)))
                .build();
    }
}
