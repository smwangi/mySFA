package com.samwan.mysfa.integrations.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** One try at sending a delivery: what the receiver answered, or why it could not be reached. */
@Entity
@Table(name = "webhook_delivery_attempts")
public class WebhookDeliveryAttempt implements Persistable<UUID> {

    public static final int RESPONSE_MAX = 1000;

    @Id
    private UUID id;

    @Column(name = "delivery_id", nullable = false, updatable = false)
    private UUID deliveryId;

    @Column(name = "attempted_at", nullable = false, updatable = false)
    private Instant attemptedAt;

    @Column(nullable = false, updatable = false)
    private boolean succeeded;

    @Column(name = "status_code", updatable = false)
    private Integer statusCode;

    @Column(name = "duration_ms", nullable = false, updatable = false)
    private int durationMs;

    @Column(length = RESPONSE_MAX, updatable = false)
    private String response;

    protected WebhookDeliveryAttempt() {
    }

    /**
     * @param statusCode the receiver's HTTP status; null if it could not be reached
     * @param response   the start of its answer, or the network error
     */
    public WebhookDeliveryAttempt(UUID id, UUID deliveryId, Instant attemptedAt, boolean succeeded, Integer statusCode,
            long durationMs, String response) {
        this.id = id;
        this.deliveryId = deliveryId;
        this.attemptedAt = attemptedAt;
        this.succeeded = succeeded;
        this.statusCode = statusCode;
        this.durationMs = (int) Math.min(Integer.MAX_VALUE, Math.max(0, durationMs));
        this.response = response == null ? null : Text.clip(response.replace("\0", ""), RESPONSE_MAX);
    }

    @Override
    public UUID getId() {
        return id;
    }

    /** Attempts are only ever inserted. */
    @Override
    public boolean isNew() {
        return true;
    }

    public UUID deliveryId() { return deliveryId; }
    public Instant attemptedAt() { return attemptedAt; }
    public boolean succeeded() { return succeeded; }
    public Integer statusCode() { return statusCode; }
    public int durationMs() { return durationMs; }
    public String response() { return response; }
}
