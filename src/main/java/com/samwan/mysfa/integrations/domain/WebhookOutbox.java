package com.samwan.mysfa.integrations.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Queues deliveries in the transaction of the change that causes them. Used while Hibernate
 * flushes (for aggregate changes), so implementations use plain JDBC, never JPA.
 */
public interface WebhookOutbox {

    /** The active subscriptions, of active clients, that want this type of event. */
    List<UUID> subscribersTo(WebhookEventType type);

    /** Queues one delivery per subscription, due now. */
    void enqueue(List<UUID> subscriptionIds, UUID eventId, WebhookEventType type, String payload, Instant now);
}
