package com.samwan.mysfa.pipeline;

import com.samwan.mysfa.shared.domain.Money;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * The pipeline module's published read API for the assistant and reports: opportunities and
 * pipeline figures within the current caller's ownership scope (ADR 0011, 0013).
 */
public interface PipelineInsights {

    /** Open, active opportunities, soonest expected close first; optionally for one account. */
    List<OpportunitySummary> openOpportunities(UUID accountId, int limit);

    /**
     * The open pipeline by stage, and what was won and lost between {@code from} and {@code to}
     * (inclusive, by close date in UTC). Amounts are totalled per currency, never converted.
     */
    PipelineSummary summary(LocalDate from, LocalDate to);

    record OpportunitySummary(UUID id, String name, UUID accountId, String stage, String status, Money amount,
            int probability, LocalDate expectedCloseDate, UUID ownerId, String nextStep) {}

    /**
     * @param truncated more opportunities matched than were counted (see {@link #MAX_COUNTED})
     */
    record PipelineSummary(LocalDate from, LocalDate to, List<StageTotal> openByStage, Outcome won, Outcome lost,
            boolean truncated) {

        public static final int MAX_COUNTED = 5000;
    }

    /** @param weighted each amount times its probability */
    record StageTotal(String stage, int position, int count, List<Money> amount, List<Money> weighted) {}

    record Outcome(int count, List<Money> amount) {}
}
