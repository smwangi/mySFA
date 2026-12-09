package com.samwan.mysfa.fieldwork;

import java.time.Instant;
import java.util.UUID;

/**
 * The fieldwork module's published write API for the assistant: the two things a rep most often
 * asks for in words. Same rules and scope as the visits API; the caller leads the visit.
 */
public interface VisitPlanner {

    /** Schedules a visit to an account the caller can see. */
    PlannedVisit schedule(UUID accountId, String reason, Instant start, Instant end);

    /** Records a visit that already happened: scheduled and completed at once, with its report. */
    PlannedVisit logCompleted(UUID accountId, String reason, Instant start, Instant end, String report);

    record PlannedVisit(UUID id, UUID accountId, String reason, Instant scheduledStart, Instant scheduledEnd,
            String status) {}
}
