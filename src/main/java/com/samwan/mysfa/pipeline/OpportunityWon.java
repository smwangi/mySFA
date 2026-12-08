package com.samwan.mysfa.pipeline;

import com.samwan.mysfa.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;

/** Published when an opportunity reaches a WON stage. Part of the pipeline module's API. */
public record OpportunityWon(UUID opportunityId, UUID accountId, UUID ownerId, Money amount, Instant wonAt) {}
