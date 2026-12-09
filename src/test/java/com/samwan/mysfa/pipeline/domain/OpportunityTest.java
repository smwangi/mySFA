package com.samwan.mysfa.pipeline.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.Money;
import com.samwan.mysfa.shared.domain.UuidV7;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OpportunityTest {

    static final Stage PROSPECTING = new Stage(UUID.randomUUID(), OpportunityStatus.OPEN, 10);
    static final Stage PROPOSAL = new Stage(UUID.randomUUID(), OpportunityStatus.OPEN, 60);
    static final Stage WON = new Stage(UUID.randomUUID(), OpportunityStatus.WON, 100);
    static final Stage LOST = new Stage(UUID.randomUUID(), OpportunityStatus.LOST, 0);
    static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

    @Test
    void opensInAnOpenStageWithItsProbability() {
        Opportunity o = opportunity();
        assertThat(o.status()).isEqualTo(OpportunityStatus.OPEN);
        assertThat(o.probability()).isEqualTo(10);
        assertRule(() -> new Opportunity(UuidV7.next(), UUID.randomUUID(), "X", null, WON), "initial-stage-closed");
    }

    @Test
    void openStagesTakeTheirDefaultOrARequestedProbability() {
        Opportunity o = opportunity();
        assertThat(o.moveTo(PROPOSAL, null, NOW)).isEqualTo(PROSPECTING.id());
        assertThat(o.probability()).isEqualTo(60);
        o.moveTo(PROSPECTING, 25, NOW);
        assertThat(o.probability()).isEqualTo(25);
        assertRule(() -> o.moveTo(PROSPECTING, null, NOW), "same-stage");
    }

    @Test
    void winningNeedsAnAmountAndIsFinal() {
        Opportunity o = opportunity();
        assertRule(() -> o.moveTo(WON, null, NOW), "amount-required");

        o.value(Money.of("500", "KES"), LocalDate.of(2026, 12, 31));
        o.moveTo(WON, 50, NOW);
        assertThat(o.status()).isEqualTo(OpportunityStatus.WON);
        assertThat(o.probability()).isEqualTo(100);
        assertThat(o.closedAt()).isEqualTo(NOW);

        assertRule(() -> o.moveTo(PROPOSAL, null, NOW), "opportunity-won");
        assertRule(() -> o.value(Money.of("600", "KES"), null), "opportunity-won");
        assertRule(() -> o.estimate(90), "opportunity-closed");
        o.value(Money.of("500", "KES"), null); // unchanged amount is fine
    }

    @Test
    void lostDealsCanBeReopened() {
        Opportunity o = opportunity();
        o.moveTo(LOST, null, NOW);
        assertThat(o.status()).isEqualTo(OpportunityStatus.LOST);
        assertThat(o.probability()).isZero();
        assertThat(o.closedAt()).isEqualTo(NOW);

        o.moveTo(PROPOSAL, null, NOW.plusSeconds(60));
        assertThat(o.status()).isEqualTo(OpportunityStatus.OPEN);
        assertThat(o.closedAt()).isNull();
    }

    @Test
    void targetsAndSalesGuardTheirAmounts() {
        assertRule(() -> new Target(UuidV7.next(), 2026, null, null, Money.of("0", "KES")), "non-positive-target");
        assertRule(() -> new Sale(UuidV7.next(), UUID.randomUUID(), null, null, LocalDate.now(), Money.of("-1", "KES")), "negative-amount");
    }

    private static Opportunity opportunity() {
        return new Opportunity(UuidV7.next(), UUID.randomUUID(), "Big deal", UUID.randomUUID(), PROSPECTING);
    }

    private static void assertRule(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessRuleViolation.class, e -> assertThat(e.code()).isEqualTo(code));
    }
}
