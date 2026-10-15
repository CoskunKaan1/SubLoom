package tr.edu.marmara.blm2005.subguard.model;

import tr.edu.marmara.blm2005.subguard.pattern.strategy.ExchangeRateProvider;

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
        BigDecimal discountFactor = HUNDRED.subtract(discountPercent).divide(HUNDRED, 4, RoundingMode.HALF_UP);
        return getBaseAmount().multiply(discountFactor).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal calculateMonthlyCostInTRY(ExchangeRateProvider rateProvider) {
        if (!isActive()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal totalAnnualInTRY = rateProvider.convertToTRY(getEffectiveAnnualAmount(), getCurrency());
        return totalAnnualInTRY.divide(MONTHS_IN_YEAR, 2, RoundingMode.HALF_UP);
    }

    @Override
    public LocalDate getNextBillingDate(LocalDate referenceDate) {
        LocalDate nextDate = getBillingStartDate();
        while (nextDate.isBefore(referenceDate)) {
            nextDate = nextDate.plusYears(1);
        }
        return nextDate;
    }

    public BigDecimal getDiscountPercent() {
        return discountPercent;
    }

    @Override
    public String getRecordTypeLabel() {
        return "Yıllık Abonelik";
    }
}
