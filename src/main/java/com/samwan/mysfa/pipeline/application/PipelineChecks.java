package com.samwan.mysfa.pipeline.application;

import com.samwan.mysfa.catalog.ProductCatalog;
import com.samwan.mysfa.customers.CustomerLookup;
import com.samwan.mysfa.customers.CustomerLookup.AccountSummary;
import com.samwan.mysfa.fieldwork.VisitLookup;
import com.samwan.mysfa.identity.OwnershipScope;
import com.samwan.mysfa.identity.StaffDirectory;
import com.samwan.mysfa.pipeline.domain.OpportunityStatus;
import com.samwan.mysfa.pipeline.domain.Stage;
import com.samwan.mysfa.reference.ReferenceLookup;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/** Checks the pipeline makes against other modules' published APIs. */
@Component
class PipelineChecks {

    private final CustomerLookup customers;
    private final ProductCatalog catalog;
    private final StaffDirectory directory;
    private final ReferenceLookup references;
    private final VisitLookup visits;

    PipelineChecks(CustomerLookup customers, ProductCatalog catalog, StaffDirectory directory, ReferenceLookup references,
            VisitLookup visits) {
        this.customers = customers;
        this.visits = visits;
        this.catalog = catalog;
        this.directory = directory;
        this.references = references;
    }

    ReferenceLookup references() {
        return references;
    }

    /** @throws BusinessRuleViolation {@code unknown-account} if it does not exist or the caller cannot see it */
    AccountSummary visibleAccount(UUID accountId) {
        return customers.visibleAccount(accountId).orElseThrow(() ->
                new BusinessRuleViolation("unknown-account", "There is no account " + accountId + "."));
    }

    void requireContactOf(UUID contactId, UUID accountId) {
        if (contactId != null && !customers.isContactOf(contactId, accountId)) {
            throw new BusinessRuleViolation("contact-not-of-account", "The contact does not belong to the account.");
        }
    }

    /** @throws BusinessRuleViolation {@code unknown-visit} or {@code visit-not-of-account} */
    void requireVisitOf(UUID visitId, UUID accountId) {
        if (visitId == null) {
            return;
        }
        var visit = visits.visibleVisit(visitId).orElseThrow(() ->
                new BusinessRuleViolation("unknown-visit", "There is no visit " + visitId + "."));
        if (!visit.accountId().equals(accountId)) {
            throw new BusinessRuleViolation("visit-not-of-account", "The visit was not to the opportunity's account.");
        }
    }

    /** A newly set product must exist and not be retired. */
    void requireProduct(UUID productId, UUID currentId) {
        if (productId == null || Objects.equals(productId, currentId)) {
            return;
        }
        var product = catalog.find(productId).orElseThrow(() ->
                new BusinessRuleViolation("unknown-product", "There is no product " + productId + "."));
        if (!product.active()) {
            throw new BusinessRuleViolation("product-retired", "The product " + product.name() + " is retired.");
        }
    }

    /** @throws BusinessRuleViolation {@code unknown-sales-stage} or {@code sales-stage-retired} */
    Stage stage(UUID stageId) {
        var state = references.salesStage(stageId).orElseThrow(() ->
                new BusinessRuleViolation("unknown-sales-stage", "There is no sales stage " + stageId + "."));
        if (!state.active()) {
            throw new BusinessRuleViolation("sales-stage-retired", "The sales stage " + state.code() + " is retired.");
        }
        return new Stage(state.id(), OpportunityStatus.valueOf(state.outcome()), state.probability());
    }

    /**
     * The owner (or seller) must be an active member of staff inside the caller's scope: reps
     * keep their own records, managers can hand them to their team, and only unrestricted callers
     * may leave them unassigned.
     */
    void requireOwner(OwnershipScope scope, UUID newOwnerId, UUID currentOwnerId) {
        if (Objects.equals(newOwnerId, currentOwnerId)) {
            return;
        }
        if (newOwnerId == null) {
            if (!scope.all()) {
                throw new AccessDeniedException("Only unrestricted callers can leave a record unassigned.");
            }
            return;
        }
        if (!scope.allows(newOwnerId)) {
            throw new AccessDeniedException("You can only assign records to yourself or your team.");
        }
        if (!directory.isActiveUser(newOwnerId)) {
            throw new BusinessRuleViolation("unknown-owner", "The owner must be an active user.");
        }
    }

    boolean isActiveUser(UUID userId) {
        return directory.isActiveUser(userId);
    }
}
