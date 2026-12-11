package kz.kbtu.onlinecourses.catalog.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Objects;

public record Money(BigDecimal amount, String currency) {
    public Money {
        Objects.requireNonNull(amount, "Price amount must not be null");
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new CatalogValidationException("Price amount must not be negative");
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);

        if (currency == null || currency.isBlank()) {
            currency = "KZT";
        } else {
            currency = currency.trim().toUpperCase(Locale.ROOT);
            if (currency.length() != 3) {
                throw new CatalogValidationException("Currency must be a 3-letter ISO code");
            }
            if (!currency.equals("KZT")) {
                throw new CatalogValidationException("Course prices must use KZT");
            }
        }
    }

    public static Money kzt(BigDecimal amount) {
        return new Money(amount, "KZT");
    }
}
