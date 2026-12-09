package com.samwan.mysfa.fieldwork.domain;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Reads which visits changed, including deleted ones, in {@code (changedAt, id)} order, for
 * clients that keep a local copy (ADR 0014). A visit's change time is when it was deleted, or
 * else when it was last updated.
 */
public interface VisitChangeLog {

    /**
     * Changes strictly after {@code (afterAt, afterId)}.
     *
     * @param leads    visits led by these users; null for every visit
     * @param attendee also visits this user attends; may be null
     */
    List<VisitChange> after(Instant afterAt, UUID afterId, Set<UUID> leads, UUID attendee, int limit);

    record VisitChange(UUID id, Instant changedAt, boolean deleted) {}
}
