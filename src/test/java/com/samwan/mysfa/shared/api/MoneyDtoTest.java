package com.samwan.mysfa.shared.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.samwan.mysfa.shared.domain.Money;
import org.junit.jupiter.api.Test;

class MoneyDtoTest {

    @Test
    void amountsShowTheCurrencysUsualDecimals() {
        assertThat(MoneyDto.of(Money.of("1500", "KES"))).isEqualTo(new MoneyDto("1500.00", "KES"));
        assertThat(MoneyDto.of(Money.of("1500", "JPY"))).isEqualTo(new MoneyDto("1500", "JPY"));
        assertThat(MoneyDto.of(Money.of("12.345", "USD"))).isEqualTo(new MoneyDto("12.345", "USD"));
        assertThat(MoneyDto.of(null)).isNull();
    }

    @Test
    void roundTripsExactly() {
        Money money = MoneyDto.toDomain(new MoneyDto("19999999.9999", "EUR"));
        assertThat(money).isEqualTo(Money.of("19999999.9999", "EUR"));
    }

    @Test
    void unknownCurrenciesAreRejected() {
        assertThatThrownBy(() -> MoneyDto.toDomain(new MoneyDto("1", "XYZ")))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.type()).isEqualTo(ProblemType.MALFORMED_REQUEST));
    }
}
