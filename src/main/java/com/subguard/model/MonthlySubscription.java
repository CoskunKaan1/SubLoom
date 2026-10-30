package com.subguard.model;

import com.subguard.pattern.strategy.ExchangeRateProvider;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Her ay düzenli yenilenen abonelikleri temsil eden somut sınıf (Concrete Class).
 */
public class MonthlySubscription extends Subscription {

    public MonthlySubscription(String title, BigDecimal baseAmount, Currency currency,
                               Category category, LocalDate billingStartDate, String associatedEmail) {
        super(title, baseAmount, currency, category, billingStartDate, associatedEmail, BillingCycle.MONTHLY);
    }

    public MonthlySubscription(String id, String title, BigDecimal baseAmount, Currency currency,
                               LocalDate billingStartDate, Category category, String associatedEmail) {
        this(id, title, baseAmount, currency, category, LocalDate.now(), billingStartDate, true, associatedEmail);
    }

    public MonthlySubscription(String id, String title, BigDecimal baseAmount, Currency currency,
                               Category category, LocalDate createdAt, LocalDate billingStartDate,
                               boolean active, String associatedEmail) {
        super(id, title, baseAmount, currency, category, createdAt, billingStartDate, active, associatedEmail, BillingCycle.MONTHLY);
    }

    @Override
    public BigDecimal calculateMonthlyCost(ExchangeRateProvider rateProvider, Currency targetCurrency) {
        if (!isActive()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        Currency target = targetCurrency == null ? Currency.TRY : targetCurrency;
        return rateProvider.convert(getEffectiveBaseAmount(), getCurrency(), target);
    }

    @Override
    public BigDecimal calculateMonthlyCostInTRY(ExchangeRateProvider rateProvider) {
        return calculateMonthlyCost(rateProvider, Currency.TRY);
    }

    @Override
    public LocalDate getNextBillingDate(LocalDate referenceDate) {
        LocalDate start = getBillingStartDate();
        long months = Math.max(0, java.time.temporal.ChronoUnit.MONTHS.between(
                java.time.YearMonth.from(start), java.time.YearMonth.from(referenceDate)));
        LocalDate nextDate = start.plusMonths(months);
        if (nextDate.isBefore(referenceDate)) {
            nextDate = start.plusMonths(months + 1);
        }
        return nextDate;
    }

    @Override
    public String getRecordTypeLabel() {
        return BillingCycle.MONTHLY.getLabel();
    }
}
