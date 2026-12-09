package com.samwan.mysfa.fieldwork;

import java.util.Optional;
import java.util.UUID;

/**
 * The fieldwork module's published API: what other modules (pipeline) may know about visits.
 * Lookups respect the current caller's scope: a visit the caller cannot see is reported as absent.
 */
public interface VisitLookup {

    /** The visit, if it exists and the caller can see it. */
    Optional<VisitSummary> visibleVisit(UUID visitId);

    record VisitSummary(UUID id, UUID accountId, UUID leadId) {}
}
