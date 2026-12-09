package com.samwan.mysfa.pipeline;

import java.time.Instant;
import java.util.UUID;

/** Published when an opportunity reaches a LOST stage. Part of the pipeline module's API. */
public record OpportunityLost(UUID opportunityId, UUID accountId, UUID ownerId, Instant lostAt) {}
