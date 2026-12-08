package com.samwan.mysfa.reference.domain;

import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/**
 * A step of the sales pipeline. Stages are ordered by {@code position}; each carries the default
 * win probability for opportunities that reach it and its {@link Outcome}. The pipeline context
 * relies on the outcome to close opportunities, so it never changes after creation.
 */
@Entity
@Table(name = "sales_stages")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class SalesStage extends ReferenceItem {

    public enum Outcome {
        /** The deal is still being worked. */
        OPEN,
        /** Reaching this stage wins the deal; probability is always 100. */
        WON,
        /** Reaching this stage loses the deal; probability is always 0. */
        LOST
    }

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private int probability;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private Outcome outcome;

    protected SalesStage() {
    }

    public SalesStage(UUID id, String code, String name, String description, boolean active,
            int position, int probability, Outcome outcome) {
        super(id, code, name, description, active);
        this.outcome = Objects.requireNonNull(outcome, "outcome");
        moveTo(position);
        changeProbability(probability);
    }

    public void moveTo(int newPosition) {
        if (newPosition < 1) {
            throw new IllegalArgumentException("Position must be at least 1");
        }
        this.position = newPosition;
    }

    /** @throws BusinessRuleViolation {@code stage-probability-fixed} for a closing stage's other probability */
    public void changeProbability(int newProbability) {
        if (newProbability < 0 || newProbability > 100) {
            throw new IllegalArgumentException("Probability must be between 0 and 100");
        }
        int required = switch (outcome) {
            case WON -> 100;
            case LOST -> 0;
            case OPEN -> newProbability;
        };
        if (newProbability != required) {
            throw new BusinessRuleViolation("stage-probability-fixed",
                    "A " + outcome + " stage always has probability " + required + ".");
        }
        this.probability = newProbability;
    }

    public int position() {
        return position;
    }

    public int probability() {
        return probability;
    }

    public Outcome outcome() {
        return outcome;
    }
}
