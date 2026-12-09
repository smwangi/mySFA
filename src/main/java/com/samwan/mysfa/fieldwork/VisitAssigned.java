package com.samwan.mysfa.fieldwork;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Published when people join an open visit: its lead when it is scheduled or handed over, and
 * newly invited attendees. Part of the fieldwork module's API.
 *
 * @param userIds who joined (not those already on the visit)
 */
public record VisitAssigned(UUID visitId, UUID accountId, String reason, Instant scheduledStart, Instant scheduledEnd,
        Set<UUID> userIds) {}
