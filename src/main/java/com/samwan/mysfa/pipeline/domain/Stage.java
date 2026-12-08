package com.samwan.mysfa.pipeline.domain;

import java.util.Objects;
import java.util.UUID;

/** What the pipeline needs to know about a sales stage (from reference data). */
public record Stage(UUID id, OpportunityStatus outcome, int defaultProbability) {

    public Stage {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(outcome, "outcome");
    }
}
