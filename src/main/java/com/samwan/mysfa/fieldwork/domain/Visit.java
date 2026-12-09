package com.samwan.mysfa.fieldwork.domain;

import com.samwan.mysfa.fieldwork.VisitAssigned;
import com.samwan.mysfa.fieldwork.VisitCompleted;
import com.samwan.mysfa.fieldwork.VisitScheduled;
import com.samwan.mysfa.shared.domain.AggregateRoot;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/**
 * A visit to a customer account (ADR 0014). It is led by one member of staff (its owner for
 * data scoping), may be attended by colleagues and the account's contacts, and moves through
 * its life only by commands:
 * <ul>
 *   <li>{@link #checkIn}: SCHEDULED to IN_PROGRESS, optionally recording where;</li>
 *   <li>{@link #complete}: SCHEDULED or IN_PROGRESS to COMPLETED, optionally with the report
 *       (a visit can be logged after the fact without a check-in);</li>
 *   <li>{@link #postpone}: a SCHEDULED visit gets a new time, and the count goes up;</li>
 *   <li>{@link #cancel}: SCHEDULED or IN_PROGRESS to CANCELLED.</li>
 * </ul>
 * COMPLETED and CANCELLED are final. The schedule changes only by postponing.
 */
@Entity
@Table(name = "visits")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class Visit extends AggregateRoot {

    public static final int REASON_MAX = 255;
    public static final int DESCRIPTION_MAX = 4000;
    public static final int NOTES_MAX = 10000;
    public static final int CANCEL_REASON_MAX = 1000;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(nullable = false, length = REASON_MAX)
    private String reason;

    @Column(length = DESCRIPTION_MAX)
    private String description;

    /** The visit report (legacy "updates"). */
    @Column(length = NOTES_MAX)
    private String notes;

    @Column(name = "activity_type_id")
    private UUID activityTypeId;

    @Column(name = "visit_mode_id")
    private UUID visitModeId;

    @Column(name = "lead_id")
    private UUID leadId;

    /** Other staff taking part (legacy "visitothers"); never includes the lead. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "visit_attendees", joinColumns = @JoinColumn(name = "visit_id"))
    @Column(name = "user_id", nullable = false)
    private Set<UUID> attendeeIds = new HashSet<>();

    /** The account's contacts who took part (legacy "present"). */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "visit_contacts", joinColumns = @JoinColumn(name = "visit_id"))
    @Column(name = "contact_id", nullable = false)
    private Set<UUID> contactIds = new HashSet<>();

    @Column(name = "scheduled_start", nullable = false)
    private Instant scheduledStart;

    @Column(name = "scheduled_end", nullable = false)
    private Instant scheduledEnd;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private VisitStatus status;

    /** How many times the visit was postponed (legacy "ispostphoned"). */
    @Column(nullable = false)
    private int postponements;

    @Column(name = "checked_in_at")
    private Instant checkedInAt;

    @Embedded
    private GeoPoint checkInLocation;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancel_reason", length = CANCEL_REASON_MAX)
    private String cancelReason;

    @Column(nullable = false)
    private boolean active;

    protected Visit() {
    }

    /** @throws BusinessRuleViolation {@code invalid-schedule} unless the visit ends after it starts */
    public Visit(UUID id, UUID accountId, String reason, UUID leadId, Instant scheduledStart, Instant scheduledEnd) {
        super(id);
        this.accountId = Objects.requireNonNull(accountId, "accountId");
        this.reason = Texts.required(reason, "reason", REASON_MAX);
        this.leadId = leadId;
        schedule(scheduledStart, scheduledEnd);
        this.status = VisitStatus.SCHEDULED;
        this.active = true;
        registerEvent(new VisitScheduled(id, accountId, leadId, scheduledStart, scheduledEnd));
        if (leadId != null) {
            announce(Set.of(leadId));
        }
    }

    /**
     * Records arrival.
     *
     * @param location where, if the device knows; may be null
     */
    public void checkIn(Instant at, GeoPoint location) {
        requireNotFinal();
        if (status == VisitStatus.IN_PROGRESS) {
            throw new BusinessRuleViolation("already-checked-in", "This visit is already checked in.");
        }
        this.status = VisitStatus.IN_PROGRESS;
        this.checkedInAt = Objects.requireNonNull(at, "at");
        this.checkInLocation = location;
    }

    /** @param report the visit report; replaces the notes when given, keeps them when null */
    public void complete(Instant at, String report) {
        requireNotFinal();
        if (report != null) {
            this.notes = Texts.optional(report, "notes", NOTES_MAX);
        }
        this.status = VisitStatus.COMPLETED;
        this.completedAt = Objects.requireNonNull(at, "at");
        registerEvent(new VisitCompleted(getId(), accountId, leadId, at));
    }

    /**
     * Moves a scheduled visit to a new time.
     *
     * @return the time it was scheduled for before
     */
    public Schedule postpone(Instant newStart, Instant newEnd) {
        requireNotFinal();
        if (status == VisitStatus.IN_PROGRESS) {
            throw new BusinessRuleViolation("visit-in-progress", "A visit that is checked in cannot be postponed.");
        }
        Schedule before = new Schedule(scheduledStart, scheduledEnd);
        if (before.equals(new Schedule(newStart, newEnd))) {
            throw new BusinessRuleViolation("same-schedule", "The visit is already scheduled for this time.");
        }
        schedule(newStart, newEnd);
        this.postponements++;
        return before;
    }

    public void cancel(Instant at, String why) {
        requireNotFinal();
        this.status = VisitStatus.CANCELLED;
        this.cancelledAt = Objects.requireNonNull(at, "at");
        this.cancelReason = Texts.optional(why, "reason", CANCEL_REASON_MAX);
    }

    public void describe(String newReason, String newDescription, String newNotes) {
        this.reason = Texts.required(newReason, "reason", REASON_MAX);
        this.description = Texts.optional(newDescription, "description", DESCRIPTION_MAX);
        this.notes = Texts.optional(newNotes, "notes", NOTES_MAX);
    }

    public void classify(UUID newActivityTypeId, UUID newVisitModeId) {
        this.activityTypeId = newActivityTypeId;
        this.visitModeId = newVisitModeId;
    }

    /** Hands the visit to another lead; they stop being listed as an attendee. */
    public void reassignTo(UUID newLeadId) {
        if (newLeadId != null && !newLeadId.equals(leadId)) {
            announce(Set.of(newLeadId));
        }
        this.leadId = newLeadId;
        if (newLeadId != null) {
            attendeeIds.remove(newLeadId);
        }
    }

    /** Replaces the attendees, keeping the rows of those who stay. The lead is never an attendee. */
    public void invite(Collection<UUID> userIds) {
        Set<UUID> wanted = new HashSet<>(userIds);
        if (leadId != null) {
            wanted.remove(leadId);
        }
        Set<UUID> joining = new HashSet<>(wanted);
        joining.removeAll(attendeeIds);
        replace(attendeeIds, wanted);
        if (!joining.isEmpty()) {
            announce(joining);
        }
    }

    /** Replaces the contacts who took part, keeping the rows of those who stay. */
    public void recordContacts(Collection<UUID> newContactIds) {
        replace(contactIds, new HashSet<>(newContactIds));
    }

    public void setActive(boolean value) {
        this.active = value;
    }

    /** Whether the user leads or attends the visit. */
    public boolean involves(UUID userId) {
        return userId != null && (userId.equals(leadId) || attendeeIds.contains(userId));
    }

    private void schedule(Instant start, Instant end) {
        Objects.requireNonNull(start, "scheduledStart");
        Objects.requireNonNull(end, "scheduledEnd");
        if (!end.isAfter(start)) {
            throw new BusinessRuleViolation("invalid-schedule", "A visit must end after it starts.");
        }
        this.scheduledStart = start;
        this.scheduledEnd = end;
    }

    private void requireNotFinal() {
        switch (status) {
            case COMPLETED -> throw new BusinessRuleViolation("visit-completed", "This visit is completed.");
            case CANCELLED -> throw new BusinessRuleViolation("visit-cancelled", "This visit is cancelled.");
            default -> { }
        }
    }

    /** Tells people who join an open visit (notifications pick it up). */
    private void announce(Set<UUID> joining) {
        if (status == VisitStatus.SCHEDULED || status == VisitStatus.IN_PROGRESS) {
            registerEvent(new VisitAssigned(getId(), accountId, reason, scheduledStart, scheduledEnd, Set.copyOf(joining)));
        }
    }

    private static void replace(Set<UUID> current, Set<UUID> wanted) {
        current.retainAll(wanted);
        current.addAll(wanted);
    }

    /** When a visit is planned to start and end. */
    public record Schedule(Instant start, Instant end) {}

    public UUID accountId() { return accountId; }
    public String reason() { return reason; }
    public String description() { return description; }
    public String notes() { return notes; }
    public UUID activityTypeId() { return activityTypeId; }
    public UUID visitModeId() { return visitModeId; }
    public UUID leadId() { return leadId; }
    public Set<UUID> attendeeIds() { return Set.copyOf(attendeeIds); }
    public Set<UUID> contactIds() { return Set.copyOf(contactIds); }
    public Instant scheduledStart() { return scheduledStart; }
    public Instant scheduledEnd() { return scheduledEnd; }
    public VisitStatus status() { return status; }
    public int postponements() { return postponements; }
    public Instant checkedInAt() { return checkedInAt; }
    public GeoPoint checkInLocation() { return checkInLocation; }
    public Instant completedAt() { return completedAt; }
    public Instant cancelledAt() { return cancelledAt; }
    public String cancelReason() { return cancelReason; }
    public boolean isActive() { return active; }
}
