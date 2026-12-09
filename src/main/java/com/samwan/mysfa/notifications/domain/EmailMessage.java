package com.samwan.mysfa.notifications.domain;

import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.domain.Persistable;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * An email in the outbox (legacy {@code email_logs}). Not an aggregate root on purpose: sending
 * changes it constantly, and those changes are delivery bookkeeping, not business changes to audit.
 */
@Entity
@Table(name = "email_messages")
@EntityListeners(AuditingEntityListener.class)
public class EmailMessage implements Persistable<UUID> {

    public static final int RECIPIENT_MAX = 320;
    public static final int SUBJECT_MAX = 400;
    public static final int ERROR_MAX = 1000;

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private EmailKind kind;

    @Column(name = "recipient_user_id")
    private UUID recipientUserId;

    @Column(nullable = false, length = RECIPIENT_MAX)
    private String recipient;

    @Column(nullable = false, length = SUBJECT_MAX)
    private String subject;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Column(name = "dedup_key", length = 200, unique = true)
    private String dedupKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EmailStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "cycle_attempts", nullable = false)
    private int cycleAttempts;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "last_error", length = ERROR_MAX)
    private String lastError;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @CreatedBy
    @Column(name = "created_by", nullable = false, updatable = false, length = 255)
    private String createdBy;

    @Version
    @Column(nullable = false)
    private Long version;

    protected EmailMessage() {
    }

    /**
     * A message to send as soon as possible.
     *
     * @param dedupKey stops the same alert being queued twice; null if not needed
     */
    public EmailMessage(UUID id, EmailKind kind, UUID recipientUserId, String recipient, String subject, String body,
            String dedupKey, Instant now) {
        this.id = Objects.requireNonNull(id, "id");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.recipientUserId = recipientUserId;
        this.recipient = Objects.requireNonNull(recipient, "recipient");
        this.subject = clip(Objects.requireNonNull(subject, "subject"), SUBJECT_MAX);
        this.body = Objects.requireNonNull(body, "body");
        this.dedupKey = dedupKey;
        this.status = EmailStatus.PENDING;
        this.nextAttemptAt = Objects.requireNonNull(now, "now");
    }

    /** The mail server accepted it. */
    public void delivered(Instant at) {
        requirePending();
        attempts++;
        cycleAttempts++;
        status = EmailStatus.SENT;
        sentAt = at;
        nextAttemptAt = null;
        lastError = null;
    }

    /**
     * Sending failed. Transient failures are retried with exponential backoff
     * ({@code backoff}, then 4x longer each time) until {@code maxAttempts}.
     *
     * @param permanent the server rejected it for good (e.g. unknown mailbox): no retry
     */
    public void deliveryFailed(Instant at, String error, boolean permanent, int maxAttempts, Duration backoff) {
        requirePending();
        attempts++;
        cycleAttempts++;
        lastError = error == null ? null : clip(error, ERROR_MAX);
        if (permanent || cycleAttempts >= maxAttempts) {
            status = EmailStatus.FAILED;
            nextAttemptAt = null;
        } else {
            nextAttemptAt = at.plus(backoff.multipliedBy(1L << (2 * Math.min(cycleAttempts - 1, 10))));
        }
    }

    /** Sends a failed message again (after fixing the mail settings or the address). */
    public void retry(Instant now) {
        if (status != EmailStatus.FAILED) {
            throw new BusinessRuleViolation("email-not-failed", "Only failed messages can be retried.");
        }
        status = EmailStatus.PENDING;
        cycleAttempts = 0;
        nextAttemptAt = now;
    }

    private void requirePending() {
        if (status != EmailStatus.PENDING) {
            throw new IllegalStateException("Message " + id + " is " + status);
        }
    }

    private static String clip(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return version == null;
    }

    public EmailKind kind() { return kind; }
    public UUID recipientUserId() { return recipientUserId; }
    public String recipient() { return recipient; }
    public String subject() { return subject; }
    public String body() { return body; }
    public String dedupKey() { return dedupKey; }
    public EmailStatus status() { return status; }
    public int attempts() { return attempts; }
    public Instant nextAttemptAt() { return nextAttemptAt; }
    public Instant sentAt() { return sentAt; }
    public String lastError() { return lastError; }
    public Instant createdAt() { return createdAt; }
    public String createdBy() { return createdBy; }
}
