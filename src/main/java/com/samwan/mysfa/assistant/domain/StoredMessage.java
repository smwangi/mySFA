package com.samwan.mysfa.assistant.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

/** A message of a conversation, as stored. Tool calls and results are kept as JSON text. Append-only. */
@Entity
@Table(name = "assistant_messages")
public class StoredMessage implements Persistable<UUID> {

    public enum Role { USER, ASSISTANT, TOOL }

    @Id
    private UUID id;

    @Column(name = "conversation_id", nullable = false, updatable = false)
    private UUID conversationId;

    @Column(nullable = false, updatable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private Role role;

    @Column(updatable = false, columnDefinition = "text")
    private String content;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "tool_calls", updatable = false, columnDefinition = "jsonb")
    private String toolCalls;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "tool_responses", updatable = false, columnDefinition = "jsonb")
    private String toolResponses;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Transient
    private boolean isNew = true;

    protected StoredMessage() {
        this.isNew = false;
    }

    public StoredMessage(UUID id, UUID conversationId, int position, Role role, String content, String toolCalls,
            String toolResponses, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.conversationId = Objects.requireNonNull(conversationId, "conversationId");
        this.position = position;
        this.role = Objects.requireNonNull(role, "role");
        this.content = content;
        this.toolCalls = toolCalls;
        this.toolResponses = toolResponses;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    public UUID conversationId() { return conversationId; }
    public int position() { return position; }
    public Role role() { return role; }
    public String content() { return content; }
    public String toolCalls() { return toolCalls; }
    public String toolResponses() { return toolResponses; }
    public Instant createdAt() { return createdAt; }
}
