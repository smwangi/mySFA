package com.samwan.mysfa.pipeline.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** One move of an opportunity between stages: the append-only history of the pipeline. */
@Entity
@Table(name = "opportunity_stage_changes")
public class StageChange implements Persistable<UUID> {

    public static final int NOTE_MAX = 1000;

    @Id
    private UUID id;

    @Column(name = "opportunity_id", nullable = false, updatable = false)
    private UUID opportunityId;

    @Column(name = "from_stage_id", updatable = false)
    private UUID fromStageId;

    @Column(name = "to_stage_id", nullable = false, updatable = false)
    private UUID toStageId;

    @Column(nullable = false, updatable = false)
    private int probability;

    /** Why, e.g. the reason a deal was lost. */
    @Column(length = NOTE_MAX, updatable = false)
    private String note;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    @Column(name = "changed_by", nullable = false, updatable = false, length = 255)
    private String changedBy;

    @Transient
    private boolean isNew;

    protected StageChange() {
    }

    public StageChange(UUID id, UUID opportunityId, UUID fromStageId, UUID toStageId, int probability, String note,
            Instant changedAt, String changedBy) {
        this.id = id;
        this.opportunityId = opportunityId;
        this.fromStageId = fromStageId;
        this.toStageId = toStageId;
        this.probability = probability;
        this.note = Texts.optional(note, "note", NOTE_MAX);
        this.changedAt = changedAt;
        this.changedBy = changedBy;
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

    public UUID opportunityId() { return opportunityId; }
    public UUID fromStageId() { return fromStageId; }
    public UUID toStageId() { return toStageId; }
    public int probability() { return probability; }
    public String note() { return note; }
    public Instant changedAt() { return changedAt; }
    public String changedBy() { return changedBy; }
}
