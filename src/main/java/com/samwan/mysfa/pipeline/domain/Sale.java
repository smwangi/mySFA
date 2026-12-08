package com.samwan.mysfa.pipeline.domain;

import com.samwan.mysfa.shared.domain.AggregateRoot;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/**
 * A completed sale (ADR 0013): recorded automatically when an opportunity is won, or entered
 * directly. Sales are what targets are measured against.
 */
@Entity
@Table(name = "sales")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class Sale extends AggregateRoot {

    public static final int DETAILS_MAX = 4000;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "product_id")
    private UUID productId;

    /** The won opportunity this sale came from; null for sales entered directly. */
    @Column(name = "opportunity_id", updatable = false)
    private UUID opportunityId;

    /** Who made the sale; decides who can see it, like an account's owner. */
    @Column(name = "sold_by")
    private UUID soldBy;

    @Column(name = "sale_date", nullable = false)
    private LocalDate saleDate;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "amount", nullable = false, precision = 19, scale = Money.SCALE)),
            @AttributeOverride(name = "currency", column = @Column(name = "currency", nullable = false, length = 3))})
    private Money amount;

    /** Where the sale counts towards country targets. */
    @Column(name = "country_id")
    private UUID countryId;

    @Column(length = DETAILS_MAX)
    private String details;

    @Column(nullable = false)
    private boolean active;

    protected Sale() {
    }

    public Sale(UUID id, UUID accountId, UUID opportunityId, UUID soldBy, LocalDate saleDate, Money amount) {
        super(id);
        this.accountId = Objects.requireNonNull(accountId, "accountId");
        this.opportunityId = opportunityId;
        this.soldBy = soldBy;
        record(saleDate, amount);
        this.active = true;
    }

    /** @throws BusinessRuleViolation {@code negative-amount} */
    public void record(LocalDate newSaleDate, Money newAmount) {
        Objects.requireNonNull(newSaleDate, "saleDate");
        Objects.requireNonNull(newAmount, "amount");
        if (newAmount.isNegative()) {
            throw new BusinessRuleViolation("negative-amount", "A sale amount cannot be negative.");
        }
        this.saleDate = newSaleDate;
        this.amount = newAmount;
    }

    public void describe(UUID newProductId, UUID newCountryId, String newDetails) {
        this.productId = newProductId;
        this.countryId = newCountryId;
        this.details = Texts.optional(newDetails, "details", DETAILS_MAX);
    }

    public void creditTo(UUID newSoldBy) {
        this.soldBy = newSoldBy;
    }

    public void setActive(boolean value) {
        this.active = value;
    }

    public UUID accountId() { return accountId; }
    public UUID productId() { return productId; }
    public UUID opportunityId() { return opportunityId; }
    public UUID soldBy() { return soldBy; }
    public LocalDate saleDate() { return saleDate; }
    public Money amount() { return amount; }
    public UUID countryId() { return countryId; }
    public String details() { return details; }
    public boolean isActive() { return active; }
}
