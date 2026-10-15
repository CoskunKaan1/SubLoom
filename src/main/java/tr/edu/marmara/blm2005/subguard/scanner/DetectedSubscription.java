package tr.edu.marmara.blm2005.subguard.scanner;

import tr.edu.marmara.blm2005.subguard.model.*;
import tr.edu.marmara.blm2005.subguard.pattern.factory.FinancialRecordFactory;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Adım 5: Bir fatura e-postasından çıkarılan, kullanıcının onayını bekleyen abonelik önerisi.
 * Immutable (değişmez) Java record yapısıdır.
 */
public record DetectedSubscription(
        String serviceName,
        BigDecimal amount,
        Currency currency,
        Category category,
        BillingCycle cycle,
        LocalDate invoiceDate,
        String accountEmail,
        String sourceDescription
) {
    /** Öneriyi Factory deseni üzerinden gerçek bir FinancialRecord nesnesine dönüştürür. */
    public FinancialRecord toFinancialRecord() {
        if (cycle == BillingCycle.ONE_TIME) {
            return FinancialRecordFactory.createOneTimeExpense(
                    serviceName, amount, currency, category, invoiceDate, accountEmail);
        }
        return FinancialRecordFactory.createSubscription(
                cycle, serviceName, amount, currency, category, invoiceDate, accountEmail);
    }
}
