package com.samwan.mysfa.fieldwork.application;

import com.samwan.mysfa.customers.CustomerLookup;
import com.samwan.mysfa.fieldwork.domain.GeoPoint;
import com.samwan.mysfa.fieldwork.domain.Postponement;
import com.samwan.mysfa.fieldwork.domain.PostponementRepository;
import com.samwan.mysfa.fieldwork.domain.Visit;
import com.samwan.mysfa.fieldwork.domain.VisitChangeLog;
import com.samwan.mysfa.fieldwork.domain.VisitChangeLog.VisitChange;
import com.samwan.mysfa.fieldwork.domain.VisitRepository;
import com.samwan.mysfa.fieldwork.domain.VisitStatus;
import com.samwan.mysfa.identity.OwnershipScope;
import com.samwan.mysfa.identity.OwnershipScopes;
import com.samwan.mysfa.identity.StaffDirectory;
import com.samwan.mysfa.reference.ReferenceList;
import com.samwan.mysfa.reference.ReferenceLookup;
import com.samwan.mysfa.shared.domain.AlreadyExistsException;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.persistence.JpaAuditingConfig;
import com.samwan.mysfa.shared.persistence.Pages;
import com.samwan.mysfa.shared.security.CurrentCaller;
import com.samwan.mysfa.shared.security.Permission;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Visits (ADR 0014). The caller sees the visits their ownership scope covers (by lead) and those
 * they attend; they change only the former. Visits outside are reported as not found.
 */
@Service
@Transactional
public class VisitService {

    /**
     * How far before {@code since} the change feed starts reading again. A change is stamped
     * when it is made but becomes visible when its transaction commits, so a change can commit
     * with a time just before one already synced; re-reading this window catches it.
     */
    public static final Duration SYNC_OVERLAP = Duration.ofSeconds(30);

    /** Everything about a visit that a PATCH may change; the schedule and status change by command. */
    public record VisitDetails(String reason, String description, String notes, UUID activityTypeId, UUID visitModeId,
            UUID leadId, Set<UUID> attendeeIds, Set<UUID> contactIds, boolean active) {

        public VisitDetails {
            attendeeIds = attendeeIds == null ? Set.of() : Set.copyOf(attendeeIds);
            contactIds = contactIds == null ? Set.of() : Set.copyOf(contactIds);
        }
    }

    /** List filters; null fields do not restrict. {@code from}/{@code to} bound the scheduled start. */
    public record VisitFilter(UUID accountId, UUID leadId, UUID attendeeId, VisitStatus status, Instant from,
            Instant to, Boolean active) {}

    /** One entry of the change feed: the visit as it is now, or null when it was deleted. */
    public record Change(UUID id, Instant changedAt, Visit visit) {

        public boolean deleted() {
            return visit == null;
        }
    }

    private final VisitRepository visits;
    private final PostponementRepository postponements;
    private final VisitChangeLog changeLog;
    private final OwnershipScopes scopes;
    private final CustomerLookup customers;
    private final StaffDirectory directory;
    private final ReferenceLookup references;
    private final Clock clock;

    VisitService(VisitRepository visits, PostponementRepository postponements, VisitChangeLog changeLog,
            OwnershipScopes scopes, CustomerLookup customers, StaffDirectory directory, ReferenceLookup references,
            Clock clock) {
        this.visits = visits;
        this.postponements = postponements;
        this.changeLog = changeLog;
        this.scopes = scopes;
        this.customers = customers;
        this.directory = directory;
        this.references = references;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Visit> list(VisitFilter f, UUID after, int limit) {
        Specification<Visit> from = f.from() == null ? null
                : (root, q, cb) -> cb.greaterThanOrEqualTo(root.get("scheduledStart"), f.from());
        Specification<Visit> to = f.to() == null ? null
                : (root, q, cb) -> cb.lessThan(root.get("scheduledStart"), f.to());
        Specification<Visit> attendee = f.attendeeId() == null ? null : attendedBy(f.attendeeId());
        return Pages.after(visits, Pages.allOf(visibleTo(scope()), Pages.equal("accountId", f.accountId()),
                Pages.equal("leadId", f.leadId()), attendee, Pages.equal("status", f.status()),
                Pages.equal("active", f.active()), from, to), after, limit);
    }

    @Transactional(readOnly = true)
    public Visit get(UUID id) {
        return visible(id, scope());
    }

    /**
     * Schedules a visit to an account the caller can see. It is led by the caller unless a lead
     * is given.
     *
     * @param requestedId an id chosen by the client (a mobile app creating visits offline), or null
     * @throws AlreadyExistsException if a visit with the requested id exists
     */
    public Visit schedule(UUID requestedId, UUID accountId, Instant start, Instant end, VisitDetails d) {
        if (requestedId != null && visits.existsById(requestedId)) {
            throw new AlreadyExistsException("Visit " + requestedId + " already exists.");
        }
        OwnershipScope scope = scope();
        var account = customers.visibleAccount(accountId).orElseThrow(() ->
                new BusinessRuleViolation("unknown-account", "There is no account " + accountId + "."));
        UUID leadId = d.leadId() != null ? d.leadId() : scope.userId();
        requireLead(scope, leadId, null);
        Visit visit = new Visit(requestedId != null ? requestedId : UuidV7.next(), account.id(), d.reason(), leadId, start, end);
        apply(visit, new VisitDetails(d.reason(), d.description(), d.notes(), d.activityTypeId(), d.visitModeId(), leadId,
                d.attendeeIds(), d.contactIds(), d.active()), true);
        return visits.save(visit); // publishes VisitScheduled
    }

    public Visit update(UUID id, Function<Visit, VisitDetails> edit) {
        OwnershipScope scope = scope();
        Visit visit = manageable(id, scope);
        VisitDetails d = edit.apply(visit);
        requireLead(scope, d.leadId(), visit.leadId());
        apply(visit, d, false);
        return visits.save(visit);
    }

    public Visit checkIn(UUID id, Consumer<Visit> precondition, GeoPoint location) {
        Visit visit = manageable(id, scope());
        precondition.accept(visit);
        visit.checkIn(clock.instant(), location);
        return visits.save(visit);
    }

    public Visit complete(UUID id, Consumer<Visit> precondition, String report) {
        Visit visit = manageable(id, scope());
        precondition.accept(visit);
        visit.complete(clock.instant(), report);
        return visits.save(visit); // publishes VisitCompleted
    }

    public Visit postpone(UUID id, Consumer<Visit> precondition, Instant start, Instant end, String reason) {
        Visit visit = manageable(id, scope());
        precondition.accept(visit);
        Visit.Schedule before = visit.postpone(start, end);
        postponements.save(new Postponement(UuidV7.next(), id, before, new Visit.Schedule(start, end), reason,
                clock.instant(), caller()));
        return visits.save(visit);
    }

    public Visit cancel(UUID id, Consumer<Visit> precondition, String reason) {
        Visit visit = manageable(id, scope());
        precondition.accept(visit);
        visit.cancel(clock.instant(), reason);
        return visits.save(visit);
    }

    @Transactional(readOnly = true)
    public List<Postponement> postponements(UUID id) {
        visible(id, scope());
        return postponements.findAllByVisitIdOrderByPostponedAtAsc(id);
    }

    /** Completed visits stay: they are the record of the work. Deactivate them instead. */
    public void delete(UUID id, Consumer<Visit> precondition) {
        Visit visit = manageable(id, scope());
        precondition.accept(visit);
        if (visit.status() == VisitStatus.COMPLETED) {
            throw new BusinessRuleViolation("visit-completed", "A completed visit cannot be deleted; deactivate it instead.");
        }
        visits.delete(visit);
    }

    /**
     * The visits the caller can see that changed, including deletions, in {@code (changedAt, id)}
     * order.
     *
     * @param since    start of a sync: changes from {@link #SYNC_OVERLAP} before this; null for everything
     * @param afterAt  continuing a sync: the position of the last change received (with {@code afterId});
     *                 overrides {@code since}
     * @param fetchSize how many changes to read
     */
    @Transactional(readOnly = true)
    public List<Change> changes(Instant since, Instant afterAt, UUID afterId, int fetchSize) {
        OwnershipScope scope = scope();
        Instant from = afterAt != null ? afterAt : since == null ? Instant.EPOCH : since.minus(SYNC_OVERLAP);
        List<VisitChange> rows = changeLog.after(from, afterAt != null ? afterId : null,
                scope.all() ? null : scope.owners(), scope.userId(), fetchSize);
        Set<UUID> live = rows.stream().filter(r -> !r.deleted()).map(VisitChange::id).collect(Collectors.toSet());
        Map<UUID, Visit> current = live.isEmpty() ? Map.of()
                : visits.findAllByIdIn(live).stream().collect(Collectors.toMap(Visit::getId, Function.identity()));
        // A visit deleted between the two reads is skipped here and reported as deleted next time.
        return rows.stream()
                .filter(r -> r.deleted() || current.containsKey(r.id()))
                .map(r -> new Change(r.id(), r.changedAt(), r.deleted() ? null : current.get(r.id())))
                .toList();
    }

    private void apply(Visit v, VisitDetails d, boolean isNew) {
        references.requireUsable(ReferenceList.ACTIVITY_TYPES, d.activityTypeId(), isNew ? null : v.activityTypeId(), "activity type");
        references.requireUsable(ReferenceList.VISIT_MODES, d.visitModeId(), isNew ? null : v.visitModeId(), "visit mode");
        Set<UUID> newAttendees = new HashSet<>(d.attendeeIds());
        newAttendees.removeAll(v.attendeeIds());
        for (UUID userId : newAttendees) {
            if (!directory.isActiveUser(userId)) {
                throw new BusinessRuleViolation("unknown-attendee", "Attendee " + userId + " is not an active user.");
            }
        }
        Set<UUID> newContacts = new HashSet<>(d.contactIds());
        newContacts.removeAll(v.contactIds());
        for (UUID contactId : newContacts) {
            if (!customers.isContactOf(contactId, v.accountId())) {
                throw new BusinessRuleViolation("contact-not-of-account", "Contact " + contactId + " does not belong to the account.");
            }
        }

        v.describe(d.reason(), d.description(), d.notes());
        v.classify(d.activityTypeId(), d.visitModeId());
        v.reassignTo(d.leadId());
        v.invite(d.attendeeIds());
        v.recordContacts(d.contactIds());
        v.setActive(d.active());
    }

    /**
     * The lead must be an active member of staff inside the caller's scope; only unrestricted
     * callers may leave a visit without one.
     */
    private void requireLead(OwnershipScope scope, UUID newLeadId, UUID currentLeadId) {
        if (Objects.equals(newLeadId, currentLeadId)) {
            return;
        }
        if (newLeadId == null) {
            if (!scope.all()) {
                throw new AccessDeniedException("Only unrestricted callers can leave a visit without a lead.");
            }
            return;
        }
        if (!scope.allows(newLeadId)) {
            throw new AccessDeniedException("You can only give visits to yourself or your team.");
        }
        if (!directory.isActiveUser(newLeadId)) {
            throw new BusinessRuleViolation("unknown-lead", "The lead must be an active user.");
        }
    }

    /** Visits whose lead is in scope, or that the caller attends; null for an unrestricted scope. */
    static Specification<Visit> visibleTo(OwnershipScope scope) {
        if (scope.all()) {
            return null;
        }
        Specification<Visit> led = scope.restrict("leadId");
        if (scope.userId() == null) {
            return led;
        }
        return led.or(attendedBy(scope.userId()));
    }

    /**
     * Visits the user attends. A join in a subquery rather than {@code isMember}, because only a
     * join applies the soft delete to the attendee rows of people who were removed.
     */
    static Specification<Visit> attendedBy(UUID userId) {
        return (root, query, cb) -> {
            Subquery<UUID> attended = query.subquery(UUID.class);
            Root<Visit> visit = attended.from(Visit.class);
            Join<Visit, UUID> attendee = visit.join("attendeeIds");
            return root.get("id").in(attended.select(visit.get("id")).where(cb.equal(attendee, userId)));
        };
    }

    private Visit visible(UUID id, OwnershipScope scope) {
        return visits.findById(id)
                .filter(v -> scope.allows(v.leadId()) || v.involves(scope.userId()))
                .orElseThrow(() -> new NotFoundException("Visit", id));
    }

    /** Attendees see a visit but only its lead's scope may change it. */
    private Visit manageable(UUID id, OwnershipScope scope) {
        Visit visit = visible(id, scope);
        if (!scope.allows(visit.leadId())) {
            throw new AccessDeniedException("Only the visit's lead or their managers can change it.");
        }
        return visit;
    }

    private OwnershipScope scope() {
        return scopes.current(Permission.FIELDWORK_ACCESS_ALL);
    }

    private static String caller() {
        String subject = CurrentCaller.subject();
        return subject == null ? JpaAuditingConfig.SYSTEM : subject;
    }
}
