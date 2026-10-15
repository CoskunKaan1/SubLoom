package tr.edu.marmara.blm2005.subguard.model;

import tr.edu.marmara.blm2005.subguard.pattern.strategy.ExchangeRateProvider;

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
                               Category category, LocalDate createdAt, LocalDate billingStartDate,
                               boolean active, String associatedEmail) {
        super(id, title, baseAmount, currency, category, createdAt, billingStartDate, active, associatedEmail, BillingCycle.MONTHLY);
    }

    @Override
    public BigDecimal calculateMonthlyCostInTRY(ExchangeRateProvider rateProvider) {
        if (!isActive()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return rateProvider.convertToTRY(getBaseAmount(), getCurrency());
    }

    @Override
    public LocalDate getNextBillingDate(LocalDate referenceDate) {
        LocalDate nextDate = getBillingStartDate();
        while (nextDate.isBefore(referenceDate)) {
            nextDate = nextDate.plusMonths(1);
        }
        return nextDate;
    }

    @Override
    public String getRecordTypeLabel() {
        return "Aylık Abonelik";
    }
}
