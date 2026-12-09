package com.samwan.mysfa.pipeline.application;

import com.samwan.mysfa.identity.OwnershipScope;
import com.samwan.mysfa.identity.OwnershipScopes;
import com.samwan.mysfa.pipeline.domain.Opportunity;
import com.samwan.mysfa.pipeline.domain.OpportunityRepository;
import com.samwan.mysfa.pipeline.domain.OpportunityStatus;
import com.samwan.mysfa.pipeline.domain.Sale;
import com.samwan.mysfa.pipeline.domain.SaleRepository;
import com.samwan.mysfa.pipeline.domain.Stage;
import com.samwan.mysfa.pipeline.domain.StageChange;
import com.samwan.mysfa.pipeline.domain.StageChangeRepository;
import com.samwan.mysfa.reference.ReferenceList;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.Money;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.persistence.JpaAuditingConfig;
import com.samwan.mysfa.shared.persistence.Pages;
import com.samwan.mysfa.shared.security.CurrentCaller;
import com.samwan.mysfa.shared.security.Permission;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Opportunities and their stage changes, within the caller's ownership scope (ADR 0013). */
@Service
@Transactional
public class OpportunityService {

    /** Everything about an opportunity that a PATCH may change; the stage changes only by transition. */
    public record OpportunityDetails(String name, String description, String nextStep, UUID contactId, UUID productId,
            UUID visitId, UUID leadSourceId, UUID opportunityTypeId, UUID industryId, UUID countryId, Money amount,
            Integer probability, LocalDate expectedCloseDate, UUID ownerId, boolean active) {}

    /** List filters; null fields do not restrict. */
    public record OpportunityFilter(String name, OpportunityStatus status, UUID stageId, UUID ownerId, UUID accountId,
            UUID productId, UUID visitId, LocalDate closingFrom, LocalDate closingTo, Boolean active) {}

    private final OpportunityRepository opportunities;
    private final StageChangeRepository history;
    private final SaleRepository sales;
    private final OwnershipScopes scopes;
    private final PipelineChecks checks;
    private final Clock clock;

    OpportunityService(OpportunityRepository opportunities, StageChangeRepository history, SaleRepository sales,
            OwnershipScopes scopes, PipelineChecks checks, Clock clock) {
        this.opportunities = opportunities;
        this.history = history;
        this.sales = sales;
        this.scopes = scopes;
        this.checks = checks;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Opportunity> list(OpportunityFilter f, UUID after, int limit) {
        Specification<Opportunity> closingFrom = f.closingFrom() == null ? null
                : (root, q, cb) -> cb.greaterThanOrEqualTo(root.get("expectedCloseDate"), f.closingFrom());
        Specification<Opportunity> closingTo = f.closingTo() == null ? null
                : (root, q, cb) -> cb.lessThanOrEqualTo(root.get("expectedCloseDate"), f.closingTo());
        return Pages.after(opportunities, Pages.allOf(scope().restrict("ownerId"),
                Pages.containsIgnoringCase("name", f.name()), Pages.equal("status", f.status()),
                Pages.equal("stageId", f.stageId()), Pages.equal("ownerId", f.ownerId()),
                Pages.equal("accountId", f.accountId()), Pages.equal("productId", f.productId()),
                Pages.equal("visitId", f.visitId()),
                Pages.equal("active", f.active()), closingFrom, closingTo), after, limit);
    }

    @Transactional(readOnly = true)
    public Opportunity get(UUID id) {
        return visible(id, scope());
    }

    /**
     * Opens an opportunity on an account the caller can see, in an open stage. It belongs to the
     * caller unless an owner is given; the industry and country default to the account's.
     */
    public Opportunity create(UUID accountId, UUID stageId, OpportunityDetails d) {
        OwnershipScope scope = scope();
        var account = checks.visibleAccount(accountId);
        Stage stage = checks.stage(stageId);
        UUID ownerId = d.ownerId() != null ? d.ownerId() : scope.userId();
        checks.requireOwner(scope, ownerId, null);
        Opportunity opportunity = new Opportunity(UuidV7.next(), account.id(), d.name(), ownerId, stage);
        UUID industryId = d.industryId() != null ? d.industryId() : account.industryId();
        UUID countryId = d.countryId() != null ? d.countryId() : account.countryId();
        apply(opportunity, new OpportunityDetails(d.name(), d.description(), d.nextStep(), d.contactId(), d.productId(),
                d.visitId(), d.leadSourceId(), d.opportunityTypeId(), industryId, countryId, d.amount(),
                d.probability() != null ? d.probability() : stage.defaultProbability(), d.expectedCloseDate(), ownerId,
                d.active()), true);
        Opportunity saved = opportunities.save(opportunity);
        history.save(new StageChange(UuidV7.next(), saved.getId(), null, stage.id(), saved.probability(), null,
                clock.instant(), caller()));
        return saved;
    }

    public Opportunity update(UUID id, Function<Opportunity, OpportunityDetails> edit) {
        OwnershipScope scope = scope();
        Opportunity opportunity = visible(id, scope);
        OpportunityDetails d = edit.apply(opportunity);
        checks.requireOwner(scope, d.ownerId(), opportunity.ownerId());
        apply(opportunity, d, false);
        return opportunities.save(opportunity);
    }

    /**
     * Moves the opportunity to another stage and records the change. Reaching a WON stage records
     * the sale, credited to the opportunity's owner, dated today.
     */
    public Opportunity moveToStage(UUID id, Consumer<Opportunity> precondition, UUID stageId, Integer probability, String note) {
        Opportunity opportunity = visible(id, scope());
        precondition.accept(opportunity);
        Stage stage = checks.stage(stageId);
        Instant now = clock.instant();
        UUID from = opportunity.moveTo(stage, probability, now);
        history.save(new StageChange(UuidV7.next(), id, from, stage.id(), opportunity.probability(), note, now, caller()));
        if (opportunity.status() == OpportunityStatus.WON) {
            Sale sale = new Sale(UuidV7.next(), opportunity.accountId(), id, opportunity.ownerId(),
                    LocalDate.ofInstant(now, ZoneOffset.UTC), opportunity.amount());
            sale.describe(opportunity.productId(), opportunity.countryId(), opportunity.name());
            sales.save(sale);
        }
        return opportunities.save(opportunity); // publishes OpportunityWon / OpportunityLost
    }

    @Transactional(readOnly = true)
    public List<StageChange> history(UUID id) {
        visible(id, scope());
        return history.findAllByOpportunityIdOrderByChangedAtAsc(id);
    }

    /** Won opportunities stay: they produced a sale. Deactivate them instead. */
    public void delete(UUID id, Consumer<Opportunity> precondition) {
        Opportunity opportunity = visible(id, scope());
        precondition.accept(opportunity);
        if (opportunity.status() == OpportunityStatus.WON) {
            throw new BusinessRuleViolation("opportunity-won", "A won opportunity cannot be deleted; deactivate it instead.");
        }
        opportunities.delete(opportunity);
    }

    private void apply(Opportunity o, OpportunityDetails d, boolean isNew) {
        var references = checks.references();
        references.requireUsable(ReferenceList.LEAD_SOURCES, d.leadSourceId(), isNew ? null : o.leadSourceId(), "lead source");
        references.requireUsable(ReferenceList.OPPORTUNITY_TYPES, d.opportunityTypeId(), isNew ? null : o.opportunityTypeId(), "opportunity type");
        references.requireUsable(ReferenceList.INDUSTRIES, d.industryId(), isNew ? null : o.industryId(), "industry");
        references.requireUsable(ReferenceList.COUNTRIES, d.countryId(), isNew ? null : o.countryId(), "country");
        if (!Objects.equals(d.contactId(), o.contactId())) {
            checks.requireContactOf(d.contactId(), o.accountId());
        }
        checks.requireProduct(d.productId(), isNew ? null : o.productId());
        if (!Objects.equals(d.visitId(), o.visitId())) {
            checks.requireVisitOf(d.visitId(), o.accountId());
        }

        o.rename(d.name());
        o.describe(d.description(), d.nextStep());
        o.link(d.contactId(), d.productId(), d.visitId());
        o.classify(d.leadSourceId(), d.opportunityTypeId(), d.industryId(), d.countryId());
        o.value(d.amount(), d.expectedCloseDate());
        if (d.probability() != null) {
            o.estimate(d.probability());
        }
        o.reassignTo(d.ownerId());
        o.setActive(d.active());
    }

    private Opportunity visible(UUID id, OwnershipScope scope) {
        return opportunities.findById(id)
                .filter(o -> scope.allows(o.ownerId()))
                .orElseThrow(() -> new NotFoundException("Opportunity", id));
    }

    private OwnershipScope scope() {
        return scopes.current(Permission.PIPELINE_ACCESS_ALL);
    }

    private static String caller() {
        String subject = CurrentCaller.subject();
        return subject == null ? JpaAuditingConfig.SYSTEM : subject;
    }
}
