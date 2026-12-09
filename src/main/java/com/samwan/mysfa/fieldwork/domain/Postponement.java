package com.samwan.mysfa.fieldwork.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** One reschedule of a visit: the append-only history behind {@link Visit#postponements()}. */
@Entity
@Table(name = "visit_postponements")
public class Postponement implements Persistable<UUID> {

    public static final int REASON_MAX = 1000;

    @Id
    private UUID id;

    @Column(name = "visit_id", nullable = false, updatable = false)
    private UUID visitId;

    @Column(name = "from_start", nullable = false, updatable = false)
    private Instant fromStart;

    @Column(name = "from_end", nullable = false, updatable = false)
    private Instant fromEnd;

    @Column(name = "to_start", nullable = false, updatable = false)
    private Instant toStart;

    @Column(name = "to_end", nullable = false, updatable = false)
    private Instant toEnd;

    @Column(length = REASON_MAX, updatable = false)
    private String reason;

    @Column(name = "postponed_at", nullable = false, updatable = false)
    private Instant postponedAt;

    @Column(name = "postponed_by", nullable = false, updatable = false, length = 255)
    private String postponedBy;

    @Transient
    private boolean isNew;

    protected Postponement() {
    }

    public Postponement(UUID id, UUID visitId, Visit.Schedule from, Visit.Schedule to, String reason,
            Instant postponedAt, String postponedBy) {
        this.id = id;
        this.visitId = visitId;
        this.fromStart = from.start();
        this.fromEnd = from.end();
        this.toStart = to.start();
        this.toEnd = to.end();
        this.reason = Texts.optional(reason, "reason", REASON_MAX);
        this.postponedAt = postponedAt;
        this.postponedBy = postponedBy;
        this.isNew = true;
    }

    @Override
    public UUID getId() {
        return id;
    }

    /** History is only ever inserted. */
    @Override
    public boolean isNew() {
        return isNew;
    }

    public UUID visitId() { return visitId; }
    public Instant fromStart() { return fromStart; }
    public Instant fromEnd() { return fromEnd; }
    public Instant toStart() { return toStart; }
    public Instant toEnd() { return toEnd; }
    public String reason() { return reason; }
    public Instant postponedAt() { return postponedAt; }
    public String postponedBy() { return postponedBy; }
}
