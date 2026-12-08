package com.samwan.mysfa.reference.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.samwan.mysfa.reference.domain.SalesStage.Outcome;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.UuidV7;
import org.junit.jupiter.api.Test;

/** Invariants of the reference entities. */
class ReferenceItemsTest {

    @Test
    void codesAreUpperCaseKeys() {
        assertThat(new Industry(UuidV7.next(), "REAL_ESTATE_2", "Real estate", null, true).code()).isEqualTo("REAL_ESTATE_2");
        for (String bad : new String[] {"retail", "2RETAIL", "RE-TAIL", "", "X".repeat(41)}) {
            assertThatIllegalArgumentException().as(bad).isThrownBy(() -> new Industry(UuidV7.next(), bad, "Retail", null, true));
        }
    }

    @Test
    void namesAreTrimmedAndRequired() {
        Industry industry = new Industry(UuidV7.next(), "RETAIL", "  Retail ", null, true);
        assertThat(industry.name()).isEqualTo("Retail");
        assertThatIllegalArgumentException().isThrownBy(() -> industry.rename(" "));
    }

    @Test
    void blankDescriptionIsRemoved() {
        Industry industry = new Industry(UuidV7.next(), "RETAIL", "Retail", "Shops", true);
        industry.describe("  ");
        assertThat(industry.description()).isNull();
    }

    @Test
    void itemsCanBeRetiredAndReactivated() {
        Industry industry = new Industry(UuidV7.next(), "RETAIL", "Retail", null, true);
        industry.retire();
        assertThat(industry.isActive()).isFalse();
        industry.activate();
        assertThat(industry.isActive()).isTrue();
    }

    @Test
    void countriesUseIsoCodes() {
        assertThat(new Country(UuidV7.next(), "KE", "Kenya", true).code()).isEqualTo("KE");
        assertThatIllegalArgumentException().isThrownBy(() -> new Country(UuidV7.next(), "XX", "Nowhere", true));
    }

    @Test
    void regionsNeedAnActiveCountry() {
        Country kenya = new Country(UuidV7.next(), "KE", "Kenya", true);
        assertThat(new Region(UuidV7.next(), kenya, "COAST", "Coast", null, true).countryId()).isEqualTo(kenya.getId());

        kenya.retire();
        assertThatThrownBy(() -> new Region(UuidV7.next(), kenya, "COAST", "Coast", null, true))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, e -> assertThat(e.code()).isEqualTo("country-retired"));
    }

    @Test
    void closingStagesHaveFixedProbabilities() {
        assertThatThrownBy(() -> stage(Outcome.WON, 90))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, e -> assertThat(e.code()).isEqualTo("stage-probability-fixed"));
        assertThatThrownBy(() -> stage(Outcome.LOST, 10)).isInstanceOf(BusinessRuleViolation.class);

        SalesStage won = stage(Outcome.WON, 100);
        assertThatThrownBy(() -> won.changeProbability(50)).isInstanceOf(BusinessRuleViolation.class);
        assertThat(won.probability()).isEqualTo(100);
    }

    @Test
    void openStagesTakeAnyProbabilityInRange() {
        SalesStage proposal = stage(Outcome.OPEN, 60);
        proposal.changeProbability(0);
        proposal.changeProbability(100);
        assertThatIllegalArgumentException().isThrownBy(() -> proposal.changeProbability(101));
        assertThatIllegalArgumentException().isThrownBy(() -> proposal.moveTo(0));
    }

    private static SalesStage stage(Outcome outcome, int probability) {
        return new SalesStage(UuidV7.next(), "STAGE", "Stage", null, true, 1, probability, outcome);
    }
}
