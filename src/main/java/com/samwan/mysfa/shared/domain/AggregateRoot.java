package com.samwan.mysfa.shared.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Transient;
import jakarta.persistence.Version;
import com.samwan.mysfa.shared.persistence.AggregateChangePublisher;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.Hibernate;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.domain.AfterDomainEventPublication;
import org.springframework.data.domain.DomainEvents;
import org.springframework.data.domain.Persistable;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Base class for aggregate roots (ADR 0002, 0004, 0006).
 *
 * <ul>
 *   <li><b>Identity:</b> a UUIDv7 assigned when the aggregate is created (by the domain or
 *       supplied by the client), never by the database, so {@link #equals} and
 *       {@link #hashCode} are stable for the object's whole life. Subclasses expose it as a
 *       typed id ({@code AccountId}, ...).</li>
 *   <li><b>Optimistic locking:</b> {@link #version()} increments on every update; the API
 *       exposes it as the ETag.</li>
 *   <li><b>Auditing:</b> who and when created and last changed it, filled from the
 *       authenticated caller. Never settable by clients.</li>
 *   <li><b>Change tracking:</b> every insert, update and delete publishes an
 *       {@link AggregateChanged}, which the audit log records (ADR 0015).</li>
 *   <li><b>Domain events:</b> {@link #registerEvent} queues events that Spring Data publishes
 *       after the repository saves the aggregate.</li>
 * </ul>
 */
@MappedSuperclass
@EntityListeners({AuditingEntityListener.class, AggregateChangePublisher.class})
public abstract class AggregateRoot implements Persistable<UUID> {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Version
    @Column(nullable = false)
    private Long version;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @CreatedBy
    @Column(nullable = false, updatable = false, length = 255)
    private String createdBy;

    @LastModifiedDate
    @Column(nullable = false)
    private Instant updatedAt;

    @LastModifiedBy
    @Column(nullable = false, length = 255)
    private String updatedBy;

    @Transient
    private final List<Object> domainEvents = new ArrayList<>();

    /** For JPA only. */
    protected AggregateRoot() {
    }

    protected AggregateRoot(UUID id) {
        this.id = Objects.requireNonNull(id, "id");
    }

    @Override
    public UUID getId() {
        return id;
    }

    /** New until first persisted: lets {@code save()} insert directly instead of merging. */
    @Override
    public boolean isNew() {
        return version == null;
    }

    /** Optimistic-locking version; {@code 0} after the first insert. */
    public long version() {
        return version == null ? 0 : version;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public String createdBy() {
        return createdBy;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public String updatedBy() {
        return updatedBy;
    }

    protected void registerEvent(Object event) {
        domainEvents.add(Objects.requireNonNull(event, "event"));
    }

    @DomainEvents
    Collection<Object> domainEvents() {
        return List.copyOf(domainEvents);
    }

    @AfterDomainEventPublication
    void clearDomainEvents() {
        domainEvents.clear();
    }

    @Override
    public final boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || Hibernate.getClass(this) != Hibernate.getClass(other)) {
            return false;
        }
        return id != null && id.equals(((AggregateRoot) other).getId());
    }

    @Override
    public final int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return Hibernate.getClass(this).getSimpleName() + "[" + id + "]";
    }
}
