package com.samwan.mysfa.shared.api;

import com.samwan.mysfa.shared.domain.Money;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.Locale;

/**
 * Money in the API (ADR 0005): the amount is a decimal <em>string</em>, so no client parses it
 * into a binary floating-point number and loses cents. Responses show at least the currency's
 * usual number of decimals, e.g. {@code {"amount": "1500.00", "currency": "KES"}}.
 */
@Schema(description = "An amount of money in one currency")
public record MoneyDto(
        @Schema(description = "Non-negative decimal, at most 4 decimal places", example = "1500.00")
        @NotNull @Pattern(regexp = "^\\d{1,15}(\\.\\d{1,4})?$", message = "must be a non-negative decimal with at most 4 decimal places")
        String amount,
        @Schema(description = "ISO 4217 code", example = "KES")
        @NotNull @Pattern(regexp = "^[A-Z]{3}$", message = "must be a three-letter ISO 4217 code")
        String currency) {

    public static MoneyDto of(Money money) {
        if (money == null) {
            return null;
        }
        int fraction = Math.max(money.currency().getDefaultFractionDigits(), 0);
        BigDecimal amount = money.amount().stripTrailingZeros();
        if (amount.scale() < fraction) {
            amount = amount.setScale(fraction);
        }
        return new MoneyDto(amount.toPlainString(), money.currency().getCurrencyCode());
    }

    /** @throws ApiException 400 if the currency is not a known ISO 4217 currency */
    public static Money toDomain(MoneyDto dto) {
        if (dto == null) {
            return null;
        }
        Currency currency;
        try {
            currency = Currency.getInstance(dto.currency().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ApiException(ProblemType.MALFORMED_REQUEST, "Unknown currency " + dto.currency() + ".");
        }
        return new Money(new BigDecimal(dto.amount()), currency);
    }
}
