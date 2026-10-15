package tr.edu.marmara.blm2005.subguard.interfaces;

import java.time.LocalDate;

/**
 * Düzenli yenilenen ve faturalandırılan nesneler için ortak arayüz.
 */
public interface Billable {
    LocalDate getNextBillingDate(LocalDate referenceDate);

    long getDaysUntilNextBilling(LocalDate referenceDate);

    default boolean isDueWithinDays(LocalDate referenceDate, int daysThreshold) {
        long days = getDaysUntilNextBilling(referenceDate);
        return days >= 0 && days <= daysThreshold;
    }
}
