package com.samwan.mysfa.pipeline.application;

import com.samwan.mysfa.identity.OwnershipScope;
import com.samwan.mysfa.identity.OwnershipScopes;
import com.samwan.mysfa.pipeline.domain.Sale;
import com.samwan.mysfa.pipeline.domain.SaleRepository;
import com.samwan.mysfa.reference.ReferenceList;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.Money;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.persistence.Pages;
import com.samwan.mysfa.shared.security.Permission;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Sales, visible to their seller's ownership scope (ADR 0013). */
@Service
@Transactional
public class SaleService {

    public record SaleDetails(UUID productId, UUID soldBy, LocalDate saleDate, Money amount, UUID countryId,
            String details, boolean active) {}

    public record SaleFilter(UUID accountId, UUID productId, UUID soldBy, UUID opportunityId, LocalDate from, LocalDate to,
            Boolean active) {}

    private final SaleRepository sales;
    private final OwnershipScopes scopes;
    private final PipelineChecks checks;

    SaleService(SaleRepository sales, OwnershipScopes scopes, PipelineChecks checks) {
        this.sales = sales;
        this.scopes = scopes;
        this.checks = checks;
    }

    @Transactional(readOnly = true)
    public List<Sale> list(SaleFilter f, UUID after, int limit) {
        Specification<Sale> from = f.from() == null ? null : (root, q, cb) -> cb.greaterThanOrEqualTo(root.get("saleDate"), f.from());
        Specification<Sale> to = f.to() == null ? null : (root, q, cb) -> cb.lessThanOrEqualTo(root.get("saleDate"), f.to());
        return Pages.after(sales, Pages.allOf(scope().restrict("soldBy"), Pages.equal("accountId", f.accountId()),
                Pages.equal("productId", f.productId()), Pages.equal("soldBy", f.soldBy()),
                Pages.equal("opportunityId", f.opportunityId()), Pages.equal("active", f.active()), from, to), after, limit);
    }

    @Transactional(readOnly = true)
    public Sale get(UUID id) {
        return visible(id, scope());
    }

    /** Records a sale made outside the pipeline; credited to the caller unless a seller is given. */
    public Sale create(UUID accountId, SaleDetails d) {
        OwnershipScope scope = scope();
        var account = checks.visibleAccount(accountId);
        UUID soldBy = d.soldBy() != null ? d.soldBy() : scope.userId();
        checks.requireOwner(scope, soldBy, null);
        Sale sale = new Sale(UuidV7.next(), account.id(), null, soldBy, d.saleDate(), d.amount());
        UUID countryId = d.countryId() != null ? d.countryId() : account.countryId();
        apply(sale, new SaleDetails(d.productId(), soldBy, d.saleDate(), d.amount(), countryId, d.details(), d.active()), true);
        return sales.save(sale);
    }

    public Sale update(UUID id, Function<Sale, SaleDetails> edit) {
        OwnershipScope scope = scope();
        Sale sale = visible(id, scope);
        SaleDetails d = edit.apply(sale);
        checks.requireOwner(scope, d.soldBy(), sale.soldBy());
        apply(sale, d, false);
        return sale;
    }

    /** Sales of won opportunities are part of the pipeline's record; deactivate them instead. */
    public void delete(UUID id, Consumer<Sale> precondition) {
        Sale sale = visible(id, scope());
        precondition.accept(sale);
        if (sale.opportunityId() != null) {
            throw new BusinessRuleViolation("sale-of-won-opportunity",
                    "This sale was recorded by winning an opportunity; deactivate it instead.");
        }
        sales.delete(sale);
    }

    private void apply(Sale sale, SaleDetails d, boolean isNew) {
        checks.requireProduct(d.productId(), isNew ? null : sale.productId());
        checks.references().requireUsable(ReferenceList.COUNTRIES, d.countryId(), isNew ? null : sale.countryId(), "country");
        sale.record(d.saleDate(), d.amount());
        sale.describe(d.productId(), d.countryId(), d.details());
        sale.creditTo(d.soldBy());
        sale.setActive(d.active());
    }

    private Sale visible(UUID id, OwnershipScope scope) {
        return sales.findById(id).filter(s -> scope.allows(s.soldBy())).orElseThrow(() -> new NotFoundException("Sale", id));
    }

    private OwnershipScope scope() {
        return scopes.current(Permission.PIPELINE_ACCESS_ALL);
    }
}
