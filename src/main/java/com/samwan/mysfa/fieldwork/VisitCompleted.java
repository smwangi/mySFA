package com.samwan.mysfa.fieldwork;

import java.time.Instant;
import java.util.UUID;

/** Published when a visit is completed. Part of the fieldwork module's API. */
public record VisitCompleted(UUID visitId, UUID accountId, UUID leadId, Instant completedAt) {}
