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
 * A sales target (quota) for one calendar year (ADR 0013), for the whole company, one country,
 * one user, or one user in one country. Attainment counts the active sales in that year that
 * match, in the target's currency.
 */
@Entity
@Table(name = "targets")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class Target extends AggregateRoot {

    public static final int MIN_YEAR = 2000;
    public static final int MAX_YEAR = 2100;

    @Column(name = "target_year", nullable = false, updatable = false)
    private int year;

    @Column(name = "country_id", updatable = false)
    private UUID countryId;

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "amount", nullable = false, precision = 19, scale = Money.SCALE)),
            @AttributeOverride(name = "currency", column = @Column(name = "currency", nullable = false, length = 3))})
    private Money amount;

    @Column(nullable = false)
    private boolean active;

    protected Target() {
    }

    public Target(UUID id, int year, UUID countryId, UUID userId, Money amount) {
        super(id);
        if (year < MIN_YEAR || year > MAX_YEAR) {
            throw new IllegalArgumentException("Year must be between " + MIN_YEAR + " and " + MAX_YEAR);
        }
        this.year = year;
        this.countryId = countryId;
        this.userId = userId;
        setAmount(amount);
        this.active = true;
    }

    /** @throws BusinessRuleViolation {@code non-positive-target} */
    public void setAmount(Money newAmount) {
        Objects.requireNonNull(newAmount, "amount");
        if (newAmount.amount().signum() <= 0) {
            throw new BusinessRuleViolation("non-positive-target", "A target must be greater than zero.");
        }
        this.amount = newAmount;
    }

    public void setActive(boolean value) {
        this.active = value;
    }

    public LocalDate firstDay() {
        return LocalDate.of(year, 1, 1);
    }

    public LocalDate lastDay() {
        return LocalDate.of(year, 12, 31);
    }

    public int year() { return year; }
    public UUID countryId() { return countryId; }
    public UUID userId() { return userId; }
    public Money amount() { return amount; }
    public boolean isActive() { return active; }
}
