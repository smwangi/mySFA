package com.samwan.mysfa.pipeline.domain;

import com.samwan.mysfa.pipeline.OpportunityLost;
import com.samwan.mysfa.pipeline.OpportunityWon;
import com.samwan.mysfa.shared.domain.AggregateRoot;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/**
 * A potential deal with an account (ADR 0013). It moves through sales stages only by
 * {@link #moveTo}, which records why the status changes:
 * <ul>
 *   <li>its status follows the stage's outcome (OPEN, WON, LOST);</li>
 *   <li>WON is final, because it produces a sale; LOST can be reopened by moving to an open stage;</li>
 *   <li>winning needs an amount; won deals have probability 100, lost ones 0;</li>
 *   <li>a won deal's amount cannot change afterwards.</li>
 * </ul>
 */
@Entity
@Table(name = "opportunities")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class Opportunity extends AggregateRoot {

    public static final int NAME_MAX = 200;
    public static final int DESCRIPTION_MAX = 4000;
    public static final int NEXT_STEP_MAX = 255;

    @Column(nullable = false, length = NAME_MAX)
    private String name;

    @Column(length = DESCRIPTION_MAX)
    private String description;

    @Column(name = "next_step", length = NEXT_STEP_MAX)
    private String nextStep;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "contact_id")
    private UUID contactId;

    @Column(name = "product_id")
    private UUID productId;

    /** The visit the opportunity came from. */
    @Column(name = "visit_id")
    private UUID visitId;

    @Column(name = "lead_source_id")
    private UUID leadSourceId;

    @Column(name = "opportunity_type_id")
    private UUID opportunityTypeId;

    @Column(name = "industry_id")
    private UUID industryId;

    @Column(name = "country_id")
    private UUID countryId;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "amount", precision = 19, scale = Money.SCALE)),
            @AttributeOverride(name = "currency", column = @Column(name = "currency", length = 3))})
    private Money amount;

    @Column(nullable = false)
    private int probability;

    @Column(name = "stage_id", nullable = false)
    private UUID stageId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OpportunityStatus status;

    @Column(name = "expected_close_date")
    private LocalDate expectedCloseDate;

    /** When it was won or lost; null while open. */
    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(nullable = false)
    private boolean active;

    protected Opportunity() {
    }

    /** @throws BusinessRuleViolation {@code initial-stage-closed} if the stage is not an open one */
    public Opportunity(UUID id, UUID accountId, String name, UUID ownerId, Stage stage) {
        super(id);
        this.accountId = Objects.requireNonNull(accountId, "accountId");
        rename(name);
        this.ownerId = ownerId;
        if (stage.outcome() != OpportunityStatus.OPEN) {
            throw new BusinessRuleViolation("initial-stage-closed", "A new opportunity must start in an open stage.");
        }
        this.stageId = stage.id();
        this.status = OpportunityStatus.OPEN;
        this.probability = stage.defaultProbability();
        this.active = true;
    }

    /**
     * Moves the opportunity to another stage.
     *
     * @param requestedProbability for an open stage, overrides the stage's default; ignored for WON/LOST
     * @return the stage it came from
     */
    public UUID moveTo(Stage stage, Integer requestedProbability, Instant at) {
        if (status == OpportunityStatus.WON) {
            throw new BusinessRuleViolation("opportunity-won", "This opportunity is won; its stage can no longer change.");
        }
        if (stage.id().equals(stageId)) {
            throw new BusinessRuleViolation("same-stage", "The opportunity is already in this stage.");
        }
        if (stage.outcome() == OpportunityStatus.WON && amount == null) {
            throw new BusinessRuleViolation("amount-required", "Set the amount before winning the opportunity.");
        }
        UUID from = stageId;
        this.stageId = stage.id();
        this.status = stage.outcome();
        this.probability = switch (stage.outcome()) {
            case WON -> 100;
            case LOST -> 0;
            case OPEN -> requestedProbability != null ? checkProbability(requestedProbability) : stage.defaultProbability();
        };
        this.closedAt = stage.outcome() == OpportunityStatus.OPEN ? null : at;
        switch (stage.outcome()) {
            case WON -> registerEvent(new OpportunityWon(getId(), accountId, ownerId, amount, at));
            case LOST -> registerEvent(new OpportunityLost(getId(), accountId, ownerId, at));
            case OPEN -> { }
        }
        return from;
    }

    public void rename(String newName) {
        this.name = Texts.required(newName, "name", NAME_MAX);
    }

    public void describe(String newDescription, String newNextStep) {
        this.description = Texts.optional(newDescription, "description", DESCRIPTION_MAX);
        this.nextStep = Texts.optional(newNextStep, "nextStep", NEXT_STEP_MAX);
    }

    public void link(UUID newContactId, UUID newProductId, UUID newVisitId) {
        this.contactId = newContactId;
        this.productId = newProductId;
        this.visitId = newVisitId;
    }

    public void classify(UUID newLeadSourceId, UUID newOpportunityTypeId, UUID newIndustryId, UUID newCountryId) {
        this.leadSourceId = newLeadSourceId;
        this.opportunityTypeId = newOpportunityTypeId;
        this.industryId = newIndustryId;
        this.countryId = newCountryId;
    }

    /** @throws BusinessRuleViolation {@code opportunity-won} if a won deal's amount would change */
    public void value(Money newAmount, LocalDate newExpectedCloseDate) {
        if (newAmount != null && newAmount.isNegative()) {
            throw new BusinessRuleViolation("negative-amount", "The amount cannot be negative.");
        }
        if (status == OpportunityStatus.WON && !Objects.equals(newAmount, amount)) {
            throw new BusinessRuleViolation("opportunity-won", "A won opportunity's amount is final; adjust its sale instead.");
        }
        this.amount = newAmount;
        this.expectedCloseDate = newExpectedCloseDate;
    }

    /** @throws BusinessRuleViolation {@code opportunity-closed} for a won or lost opportunity */
    public void estimate(int newProbability) {
        if (newProbability == probability) {
            return;
        }
        if (status != OpportunityStatus.OPEN) {
            throw new BusinessRuleViolation("opportunity-closed", "A closed opportunity's probability is fixed.");
        }
        this.probability = checkProbability(newProbability);
    }

    public void reassignTo(UUID newOwnerId) {
        this.ownerId = newOwnerId;
    }

    public void setActive(boolean value) {
        this.active = value;
    }

    private static int checkProbability(int value) {
        if (value < 0 || value > 100) {
            throw new IllegalArgumentException("Probability must be between 0 and 100");
        }
        return value;
    }

    public String name() { return name; }
    public String description() { return description; }
    public String nextStep() { return nextStep; }
    public UUID accountId() { return accountId; }
    public UUID contactId() { return contactId; }
    public UUID productId() { return productId; }
    public UUID visitId() { return visitId; }
    public UUID leadSourceId() { return leadSourceId; }
    public UUID opportunityTypeId() { return opportunityTypeId; }
    public UUID industryId() { return industryId; }
    public UUID countryId() { return countryId; }
    public Money amount() { return amount; }
    public int probability() { return probability; }
    public UUID stageId() { return stageId; }
    public OpportunityStatus status() { return status; }
    public LocalDate expectedCloseDate() { return expectedCloseDate; }
    public Instant closedAt() { return closedAt; }
    public UUID ownerId() { return ownerId; }
    public boolean isActive() { return active; }
}
