package com.subguard.model;

import com.subguard.pattern.strategy.ExchangeRateProvider;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Yılda bir kez ödenen abonelikleri temsil eden somut sınıf (Concrete Class).
 * Çok biçimlilik (Polymorphism) kapsamında yıllık ücreti 12 aya bölerek aylık bütçe yükünü hesaplar.
 */
public class AnnualSubscription extends Subscription {
    private static final BigDecimal MONTHS_IN_YEAR = new BigDecimal("12");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private BigDecimal discountPercent;

    public AnnualSubscription(String title, BigDecimal annualAmount, Currency currency,
                              Category category, LocalDate billingStartDate,
                              String associatedEmail, BigDecimal discountPercent) {
        super(title, annualAmount, currency, category, billingStartDate, associatedEmail, BillingCycle.ANNUAL);
        setDiscountPercent(discountPercent);
    }

    public AnnualSubscription(String title, BigDecimal annualAmount, Currency currency,
                              Category category, LocalDate billingStartDate, String associatedEmail) {
        this(title, annualAmount, currency, category, billingStartDate, associatedEmail, BigDecimal.ZERO);
    }

    public AnnualSubscription(String id, String title, BigDecimal annualAmount, Currency currency,
                              Category category, LocalDate createdAt, LocalDate billingStartDate,
                              boolean active, String associatedEmail, BigDecimal discountPercent) {
        super(id, title, annualAmount, currency, category, createdAt, billingStartDate, active, associatedEmail, BillingCycle.ANNUAL);
        setDiscountPercent(discountPercent);
    }

    public final void setDiscountPercent(BigDecimal discountPercent) {
        if (discountPercent == null || discountPercent.compareTo(BigDecimal.ZERO) < 0
                || discountPercent.compareTo(HUNDRED) >= 0) {
            this.discountPercent = BigDecimal.ZERO;
        } else {
            this.discountPercent = discountPercent;
        }
    }

    public BigDecimal getEffectiveAnnualAmount() {
        return getEffectiveBaseAmount()
                .multiply(HUNDRED.subtract(discountPercent))
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal calculateMonthlyCost(ExchangeRateProvider rateProvider, Currency targetCurrency) {
        if (!isActive()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        Currency target = targetCurrency == null ? Currency.TRY : targetCurrency;
        BigDecimal totalAnnualInTarget = rateProvider.convert(getEffectiveAnnualAmount(), getCurrency(), target);
        return totalAnnualInTarget.divide(MONTHS_IN_YEAR, 2, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal calculateMonthlyCostInTRY(ExchangeRateProvider rateProvider) {
        return calculateMonthlyCost(rateProvider, Currency.TRY);
    }

    @Override
    public LocalDate getNextBillingDate(LocalDate referenceDate) {
        LocalDate start = getBillingStartDate();
        long years = Math.max(0, (long) referenceDate.getYear() - start.getYear());
        LocalDate nextDate = start.plusYears(years);
        if (nextDate.isBefore(referenceDate)) {
            nextDate = start.plusYears(years + 1);
        }
        return nextDate;
    }

    public BigDecimal getDiscountPercent() {
        return discountPercent;
    }

    @Override
    public String getRecordTypeLabel() {
        return BillingCycle.ANNUAL.getLabel();
    }
}
