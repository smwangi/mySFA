package com.samwan.mysfa.fieldwork;

import java.time.Instant;
import java.util.UUID;

/** Published when a visit is scheduled. Part of the fieldwork module's API. */
public record VisitScheduled(UUID visitId, UUID accountId, UUID leadId, Instant scheduledStart, Instant scheduledEnd) {}
