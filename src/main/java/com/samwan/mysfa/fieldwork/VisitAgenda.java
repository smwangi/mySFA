package com.samwan.mysfa.fieldwork;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The fieldwork module's published API for scheduled jobs (activity alerts): open, active visits
 * by time window. Not scoped to a caller: use it only for work done on the system's behalf, and
 * share a visit only with the people on it.
 */
public interface VisitAgenda {

    /** Scheduled visits starting in {@code [from, to)}. */
    List<AgendaItem> startingBetween(Instant from, Instant to);

    /** Visits not completed or cancelled whose scheduled end is in {@code [from, to)}. */
    List<AgendaItem> endedUnfinishedBetween(Instant from, Instant to);

    record AgendaItem(UUID visitId, UUID accountId, String reason, Instant scheduledStart, Instant scheduledEnd,
            UUID leadId, Set<UUID> attendeeIds) {

        /** The lead, if any, then the attendees. */
        public Set<UUID> participants() {
            Set<UUID> all = new LinkedHashSet<>();
            if (leadId != null) {
                all.add(leadId);
            }
            all.addAll(attendeeIds);
            return all;
        }
    }
}
