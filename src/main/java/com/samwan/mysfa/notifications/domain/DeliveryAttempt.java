package com.samwan.mysfa.notifications.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** One try at handing a message to the mail server (legacy {@code response_code}, {@code response_text}). Append-only. */
@Entity
@Table(name = "email_delivery_attempts")
public class DeliveryAttempt implements Persistable<UUID> {

    public static final int RESPONSE_CODE_MAX = 20;
    public static final int RESPONSE_TEXT_MAX = 1000;

    @Id
    private UUID id;

    @Column(name = "message_id", nullable = false, updatable = false)
    private UUID messageId;

    @Column(name = "attempted_at", nullable = false, updatable = false)
    private Instant attemptedAt;

    @Column(nullable = false, updatable = false)
    private boolean succeeded;

    @Column(name = "response_code", length = RESPONSE_CODE_MAX, updatable = false)
    private String responseCode;

    @Column(name = "response_text", length = RESPONSE_TEXT_MAX, updatable = false)
    private String responseText;

    @Transient
    private boolean isNew = true;

    protected DeliveryAttempt() {
        this.isNew = false;
    }

    public DeliveryAttempt(UUID id, UUID messageId, Instant attemptedAt, boolean succeeded, String responseCode,
            String responseText) {
        this.id = Objects.requireNonNull(id, "id");
        this.messageId = Objects.requireNonNull(messageId, "messageId");
        this.attemptedAt = Objects.requireNonNull(attemptedAt, "attemptedAt");
        this.succeeded = succeeded;
        this.responseCode = clip(responseCode, RESPONSE_CODE_MAX);
        this.responseText = clip(responseText, RESPONSE_TEXT_MAX);
    }

    private static String clip(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    public UUID messageId() { return messageId; }
    public Instant attemptedAt() { return attemptedAt; }
    public boolean succeeded() { return succeeded; }
    public String responseCode() { return responseCode; }
    public String responseText() { return responseText; }
}
