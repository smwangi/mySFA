package com.samwan.mysfa.fieldwork;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The fieldwork module's published API: what other modules (pipeline) may know about visits.
 * Lookups respect the current caller's scope: a visit the caller cannot see is reported as absent.
 */
public interface VisitLookup {

    /** The visit, if it exists and the caller can see it. */
    Optional<VisitSummary> visibleVisit(UUID visitId);

    /**
     * Active visits the caller can see (they lead it, it is in their scope, or they attend it)
     * starting in {@code [from, to)}, soonest first, any status.
     */
    List<VisitInfo> visitsBetween(Instant from, Instant to, int limit);

    record VisitSummary(UUID id, UUID accountId, UUID leadId) {}

    /** @param status SCHEDULED, IN_PROGRESS, COMPLETED or CANCELLED */
    record VisitInfo(UUID id, UUID accountId, String reason, Instant scheduledStart, Instant scheduledEnd, String status,
            UUID leadId) {}
}
