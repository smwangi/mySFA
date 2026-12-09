package com.samwan.mysfa.notifications.application;

import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code mysfa.notifications.*}.
 *
 * @param from           the sender address
 * @param timeZone       how times are written in messages
 * @param maxAttempts    tries before a message is given up on
 * @param retryBackoff   wait after the first failure; each later wait is 4x longer
 * @param batchSize      messages sent per dispatcher run
 * @param reminderAhead  how long before a visit starts its reminder goes out
 * @param overdueAfter   how long after a visit's scheduled end, still open, it counts as overdue
 * @param overdueWindow  how far back the overdue check looks (so a long outage does not flood inboxes)
 */
@ConfigurationProperties("mysfa.notifications")
public record NotificationProperties(String from, ZoneId timeZone, int maxAttempts, Duration retryBackoff, int batchSize,
        Duration reminderAhead, Duration overdueAfter, Duration overdueWindow) {

    public NotificationProperties {
        if (from == null || from.isBlank()) {
            throw new IllegalArgumentException("mysfa.notifications.from is required");
        }
        timeZone = timeZone == null ? ZoneId.of("UTC") : timeZone;
        maxAttempts = maxAttempts < 1 ? 5 : maxAttempts;
        retryBackoff = retryBackoff == null ? Duration.ofMinutes(1) : retryBackoff;
        batchSize = batchSize < 1 ? 20 : batchSize;
        reminderAhead = reminderAhead == null ? Duration.ofHours(24) : reminderAhead;
        overdueAfter = overdueAfter == null ? Duration.ofHours(1) : overdueAfter;
        overdueWindow = overdueWindow == null ? Duration.ofDays(2) : overdueWindow;
    }
}
