package com.samwan.mysfa.integrations.domain;

import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * One event on its way to one subscription. Its id is sent as {@code webhook-id} and stays the
 * same across retries, so receivers can drop repeats. Not an aggregate root on purpose: sending
 * changes it constantly, and that is delivery bookkeeping, not a business change to audit.
 */
@Entity
@Table(name = "webhook_deliveries")
public class WebhookDelivery implements Persistable<UUID> {

    public static final int ERROR_MAX = 1000;

    @Id
    private UUID id;

    @Column(name = "subscription_id", nullable = false, updatable = false)
    private UUID subscriptionId;

    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "event_type", nullable = false, updatable = false, length = 60)
    private String eventType;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DeliveryStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "cycle_attempts", nullable = false)
    private int cycleAttempts;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "last_error", length = ERROR_MAX)
    private String lastError;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected WebhookDelivery() {
    }

    /** A delivery to send as soon as possible. */
    public WebhookDelivery(UUID id, UUID subscriptionId, UUID eventId, String eventType, String payload, Instant now) {
        this.id = Objects.requireNonNull(id, "id");
        this.subscriptionId = Objects.requireNonNull(subscriptionId, "subscriptionId");
        this.eventId = Objects.requireNonNull(eventId, "eventId");
        this.eventType = Objects.requireNonNull(eventType, "eventType");
        this.payload = Objects.requireNonNull(payload, "payload");
        this.status = DeliveryStatus.PENDING;
        this.nextAttemptAt = Objects.requireNonNull(now, "now");
        this.createdAt = now;
    }

    /** The receiver answered 2xx. */
    public void delivered(Instant at) {
        requirePending();
        attempts++;
        cycleAttempts++;
        status = DeliveryStatus.DELIVERED;
        deliveredAt = at;
        finishedAt = at;
        nextAttemptAt = null;
        lastError = null;
    }

    /**
     * The attempt failed. It is retried with exponential backoff ({@code backoff}, then 4x longer
     * each time, never more than {@code maxBackoff}) until {@code maxAttempts}.
     *
     * @param permanent no point retrying (e.g. the receiver answered 410 Gone)
     */
    public void failed(Instant at, String error, boolean permanent, int maxAttempts, Duration backoff, Duration maxBackoff) {
        requirePending();
        attempts++;
        cycleAttempts++;
        lastError = Text.clip(error, ERROR_MAX);
        if (permanent || cycleAttempts >= maxAttempts) {
            status = DeliveryStatus.FAILED;
            finishedAt = at;
            nextAttemptAt = null;
        } else {
            Duration wait = backoff.multipliedBy(1L << (2 * Math.min(cycleAttempts - 1, 15)));
            nextAttemptAt = at.plus(wait.compareTo(maxBackoff) > 0 ? maxBackoff : wait);
        }
    }

    /** Sends it again now, with a fresh set of retries, e.g. after the receiver was fixed or lost data. */
    public void redeliver(Instant now) {
        if (status == DeliveryStatus.PENDING) {
            throw new BusinessRuleViolation("delivery-pending", "The delivery is still being sent.");
        }
        status = DeliveryStatus.PENDING;
        cycleAttempts = 0;
        nextAttemptAt = now;
        deliveredAt = null;
        finishedAt = null;
    }

    private void requirePending() {
        if (status != DeliveryStatus.PENDING) {
            throw new IllegalStateException("Delivery " + id + " is " + status);
        }
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return version == null;
    }

    public UUID subscriptionId() { return subscriptionId; }
    public UUID eventId() { return eventId; }
    public String eventType() { return eventType; }
    public String payload() { return payload; }
    public DeliveryStatus status() { return status; }
    public int attempts() { return attempts; }
    public Instant nextAttemptAt() { return nextAttemptAt; }
    public Instant deliveredAt() { return deliveredAt; }
    public String lastError() { return lastError; }
    public Instant createdAt() { return createdAt; }
}
