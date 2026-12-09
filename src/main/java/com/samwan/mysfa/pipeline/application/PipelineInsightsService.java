package com.samwan.mysfa.pipeline.application;

import com.samwan.mysfa.identity.OwnershipScopes;
import com.samwan.mysfa.pipeline.PipelineInsights;
import com.samwan.mysfa.pipeline.domain.Opportunity;
import com.samwan.mysfa.pipeline.domain.OpportunityRepository;
import com.samwan.mysfa.pipeline.domain.OpportunityStatus;
import com.samwan.mysfa.reference.ReferenceLookup;
import com.samwan.mysfa.reference.ReferenceLookup.SalesStageState;
import com.samwan.mysfa.shared.domain.Money;
import com.samwan.mysfa.shared.persistence.Pages;
import com.samwan.mysfa.shared.security.Permission;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class PipelineInsightsService implements PipelineInsights {

    private final OpportunityRepository opportunities;
    private final OwnershipScopes scopes;
    private final ReferenceLookup references;

    PipelineInsightsService(OpportunityRepository opportunities, OwnershipScopes scopes, ReferenceLookup references) {
        this.opportunities = opportunities;
        this.scopes = scopes;
        this.references = references;
    }

    @Override
    public List<OpportunitySummary> openOpportunities(UUID accountId, int limit) {
        Specification<Opportunity> spec = Pages.allOf(inScope(), Pages.equal("status", OpportunityStatus.OPEN),
                Pages.equal("active", true), Pages.equal("accountId", accountId));
        Map<UUID, Optional<SalesStageState>> stages = new HashMap<>();
        return find(spec, Sort.by(Sort.Order.asc("expectedCloseDate").nullsLast(), Sort.Order.asc("id")), limit).stream()
                .map(o -> new OpportunitySummary(o.getId(), o.name(), o.accountId(),
                        stages.computeIfAbsent(o.stageId(), references::salesStage).map(SalesStageState::name).orElse(null),
                        o.status().name(), o.amount(), o.probability(), o.expectedCloseDate(), o.ownerId(), o.nextStep()))
                .toList();
    }

    @Override
    public PipelineSummary summary(LocalDate from, LocalDate to) {
        List<Opportunity> open = find(Pages.allOf(inScope(), Pages.equal("status", OpportunityStatus.OPEN),
                Pages.equal("active", true)), Sort.by("id"), PipelineSummary.MAX_COUNTED + 1);
        Specification<Opportunity> closed = (root, q, cb) -> cb.and(
                cb.greaterThanOrEqualTo(root.get("closedAt"), from.atStartOfDay(ZoneOffset.UTC).toInstant()),
                cb.lessThan(root.get("closedAt"), to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()));
        List<Opportunity> closedInPeriod = find(Pages.allOf(inScope(), closed), Sort.by("id"), PipelineSummary.MAX_COUNTED + 1);
        boolean truncated = open.size() > PipelineSummary.MAX_COUNTED || closedInPeriod.size() > PipelineSummary.MAX_COUNTED;

        Map<UUID, List<Opportunity>> byStage = new HashMap<>();
        open.stream().limit(PipelineSummary.MAX_COUNTED).forEach(o -> byStage.computeIfAbsent(o.stageId(), k -> new ArrayList<>()).add(o));
        List<StageTotal> stages = byStage.entrySet().stream().map(e -> {
            Optional<SalesStageState> stage = references.salesStage(e.getKey());
            List<Opportunity> items = e.getValue();
            return new StageTotal(stage.map(SalesStageState::name).orElse("Unknown stage"),
                    stage.map(SalesStageState::position).orElse(Integer.MAX_VALUE), items.size(),
                    totals(items, false), totals(items, true));
        }).sorted(Comparator.comparingInt(StageTotal::position).thenComparing(StageTotal::stage)).toList();

        List<Opportunity> counted = closedInPeriod.stream().limit(PipelineSummary.MAX_COUNTED).toList();
        List<Opportunity> won = counted.stream().filter(o -> o.status() == OpportunityStatus.WON).toList();
        List<Opportunity> lost = counted.stream().filter(o -> o.status() == OpportunityStatus.LOST).toList();
        return new PipelineSummary(from, to, stages, new Outcome(won.size(), totals(won, false)),
                new Outcome(lost.size(), totals(lost, false)), truncated);
    }

    private List<Opportunity> find(Specification<Opportunity> spec, Sort sort, int limit) {
        Specification<Opportunity> all = spec != null ? spec : (root, q, cb) -> cb.conjunction();
        return opportunities.findBy(all, query -> query.sortBy(sort).limit(limit).all());
    }

    private Specification<Opportunity> inScope() {
        return scopes.current(Permission.PIPELINE_ACCESS_ALL).restrict("ownerId");
    }

    private static List<Money> totals(List<Opportunity> items, boolean weighted) {
        Map<Currency, BigDecimal> sums = new TreeMap<>(Comparator.comparing(Currency::getCurrencyCode));
        for (Opportunity o : items) {
            if (o.amount() == null) {
                continue;
            }
            BigDecimal value = weighted
                    ? o.amount().amount().multiply(BigDecimal.valueOf(o.probability())).divide(BigDecimal.valueOf(100), Money.SCALE, RoundingMode.HALF_UP)
                    : o.amount().amount();
            sums.merge(o.amount().currency(), value, BigDecimal::add);
        }
        return sums.entrySet().stream().map(e -> new Money(e.getValue(), e.getKey())).toList();
    }
}
