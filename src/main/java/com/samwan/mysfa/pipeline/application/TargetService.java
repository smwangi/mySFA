package com.samwan.mysfa.pipeline.application;

import com.samwan.mysfa.identity.OwnershipScope;
import com.samwan.mysfa.identity.OwnershipScopes;
import com.samwan.mysfa.pipeline.domain.SaleRepository;
import com.samwan.mysfa.pipeline.domain.Target;
import com.samwan.mysfa.pipeline.domain.TargetRepository;
import com.samwan.mysfa.reference.ReferenceList;
import com.samwan.mysfa.shared.domain.AlreadyExistsException;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.Money;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.persistence.Pages;
import com.samwan.mysfa.shared.security.Permission;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sales targets and how far sales have got towards them (ADR 0013). Company and country targets
 * are visible to everyone; a person's target to those whose scope includes that person.
 */
@Service
@Transactional
public class TargetService {

    /** @param missedSales matching sales in another currency, which are not counted */
    public record Attainment(Target target, Money achieved, BigDecimal percent, long missedSales) {}

    private final TargetRepository targets;
    private final SaleRepository sales;
    private final OwnershipScopes scopes;
    private final PipelineChecks checks;

    TargetService(TargetRepository targets, SaleRepository sales, OwnershipScopes scopes, PipelineChecks checks) {
        this.targets = targets;
        this.sales = sales;
        this.scopes = scopes;
        this.checks = checks;
    }

    @Transactional(readOnly = true)
    public List<Target> list(Integer year, UUID countryId, UUID userId, Boolean active, UUID after, int limit) {
        return Pages.after(targets, Pages.allOf(visibleSpec(scope()), Pages.equal("year", year),
                Pages.equal("countryId", countryId), Pages.equal("userId", userId), Pages.equal("active", active)), after, limit);
    }

    @Transactional(readOnly = true)
    public Target get(UUID id) {
        return visible(id, scope());
    }

    /** One target per year, country and person (any of which may be "all"). */
    public Target create(int year, UUID countryId, UUID userId, Money amount) {
        checks.references().requireUsable(ReferenceList.COUNTRIES, countryId, null, "country");
        if (userId != null && !checks.isActiveUser(userId)) {
            throw new BusinessRuleViolation("unknown-user", "The target's user must be an active user.");
        }
        Specification<Target> same = Pages.allOf(Pages.equal("year", year), sameOrBothNull("countryId", countryId),
                sameOrBothNull("userId", userId));
        if (targets.exists(same)) {
            throw new AlreadyExistsException("There is already a target for this year, country and user.");
        }
        return targets.save(new Target(UuidV7.next(), year, countryId, userId, amount));
    }

    /** {@code edit} checks the precondition and applies the new amount and status. */
    public Target update(UUID id, Consumer<Target> edit) {
        Target target = visible(id, scope());
        edit.accept(target);
        return target;
    }

    public void delete(UUID id, Consumer<Target> precondition) {
        Target target = visible(id, scope());
        precondition.accept(target);
        targets.delete(target);
    }

    /** Active sales in the target's year that match its country and person, in its currency. */
    @Transactional(readOnly = true)
    public Attainment attainment(UUID id) {
        Target target = visible(id, scope());
        Money goal = target.amount();
        BigDecimal total = sales.total(target.firstDay(), target.lastDay(), goal.currency(), target.countryId(), target.userId());
        long missed = sales.countInOtherCurrencies(target.firstDay(), target.lastDay(), goal.currency(),
                target.countryId(), target.userId());
        BigDecimal percent = total.multiply(BigDecimal.valueOf(100)).divide(goal.amount(), 1, RoundingMode.HALF_UP);
        return new Attainment(target, new Money(total, goal.currency()), percent, missed);
    }

    private Target visible(UUID id, OwnershipScope scope) {
        return targets.findById(id)
                .filter(t -> t.userId() == null || scope.allows(t.userId()))
                .orElseThrow(() -> new NotFoundException("Target", id));
    }

    private static Specification<Target> visibleSpec(OwnershipScope scope) {
        if (scope.all()) {
            return null;
        }
        return (root, q, cb) -> scope.owners().isEmpty()
                ? cb.isNull(root.get("userId"))
                : cb.or(cb.isNull(root.get("userId")), root.get("userId").in(scope.owners()));
    }

    private static Specification<Target> sameOrBothNull(String attribute, UUID value) {
        return value == null ? (root, q, cb) -> cb.isNull(root.get(attribute)) : Pages.equal(attribute, value);
    }

    private OwnershipScope scope() {
        return scopes.current(Permission.PIPELINE_ACCESS_ALL);
    }
}
