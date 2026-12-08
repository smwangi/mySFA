package com.samwan.mysfa.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void equalAmountsAreEqualRegardlessOfScale() {
        assertThat(Money.of("10", "KES")).isEqualTo(Money.of("10.0000", "KES"));
        assertThat(Money.of("10", "KES").amount()).isEqualByComparingTo("10");
    }

    @Test
    void rejectsMoreThanFourDecimalPlaces() {
        assertThatThrownBy(() -> Money.of("1.23456", "USD"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at most 4 decimal places");
    }

    @Test
    void addsAndSubtractsInTheSameCurrency() {
        assertThat(Money.of("10.50", "KES").plus(Money.of("0.25", "KES"))).isEqualTo(Money.of("10.75", "KES"));
        assertThat(Money.of("1", "KES").minus(Money.of("2", "KES")).isNegative()).isTrue();
    }

    @Test
    void refusesToMixCurrencies() {
        assertThatThrownBy(() -> Money.of("1", "KES").plus(Money.of("1", "USD")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Currency mismatch");
    }

    @Test
    void multipliesWithBankersRounding() {
        // 0.00005 is exactly half a unit in the 4th place: half-even rounds 0.00005 down, 0.00015 up.
        assertThat(Money.of("0.0001", "USD").times(new BigDecimal("0.5")).amount()).isEqualByComparingTo("0.0000");
        assertThat(Money.of("0.0003", "USD").times(new BigDecimal("0.5")).amount()).isEqualByComparingTo("0.0002");
    }

    @Test
    void printsAmountAndCurrency() {
        assertThat(Money.of("99.9", "EUR")).hasToString("99.9000 EUR");
    }
}
