package com.samwan.mysfa.assistant.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * One user's conversation with the assistant. Not an audited aggregate: the actions the assistant
 * takes are audited on the records they change, as the user (ADR 0015).
 */
@Entity
@Table(name = "assistant_conversations")
public class Conversation implements Persistable<UUID> {

    public static final int TITLE_MAX = 200;

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false, length = 255)
    private String owner;

    @Column(nullable = false, length = TITLE_MAX)
    private String title;

    @Column(name = "awaiting_decision", nullable = false)
    private boolean awaitingDecision;

    @Column(name = "message_count", nullable = false)
    private int messageCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected Conversation() {
    }

    public Conversation(UUID id, String owner, String firstQuestion, Instant now) {
        this.id = Objects.requireNonNull(id, "id");
        this.owner = Objects.requireNonNull(owner, "owner");
        String text = firstQuestion.strip().replaceAll("\\s+", " ");
        this.title = text.length() <= 80 ? text : text.substring(0, 79) + "…";
        this.createdAt = now;
        this.updatedAt = now;
    }

    public boolean isOwnedBy(String subject) {
        return owner.equals(subject);
    }

    /** Records that messages were added; returns the position of the first. */
    public int append(int count, boolean nowAwaitingDecision, Instant now) {
        int first = messageCount;
        messageCount += count;
        awaitingDecision = nowAwaitingDecision;
        updatedAt = now;
        return first;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return version == null;
    }

    public String owner() { return owner; }
    public String title() { return title; }
    public boolean awaitingDecision() { return awaitingDecision; }
    public int messageCount() { return messageCount; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
}
