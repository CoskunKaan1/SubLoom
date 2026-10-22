package com.subguard.pattern.factory;

import com.subguard.model.*;
import com.subguard.model.Currency;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Factory Method Tasarım Deseni: İstenen periyot ve parametrelere göre uygun alt sınıf nesnesini üretir.
 */
public final class FinancialRecordFactory {

    private FinancialRecordFactory() {
    }

    public static Subscription createSubscription(BillingCycle cycle, String title, BigDecimal amount,
                                                  Currency currency, Category category,
                                                  LocalDate startDate, String email) {
        return switch (cycle) {
            case MONTHLY -> new MonthlySubscription(title, amount, currency, category, startDate, email);
            case ANNUAL -> new AnnualSubscription(title, amount, currency, category, startDate, email);
            case ONE_TIME -> throw new IllegalArgumentException(
                    "Tek seferlik harcamalar için createOneTimeExpense metodunu kullanın.");
        };
    }

    public static AnnualSubscription createDiscountedAnnualSubscription(
            String title, BigDecimal annualAmount, Currency currency, Category category,
            LocalDate startDate, String email, BigDecimal discountPercent) {
        return new AnnualSubscription(title, annualAmount, currency, category, startDate, email, discountPercent);
    }

    public static OneTimeExpense createOneTimeExpense(String title, BigDecimal amount, Currency currency,
                                                      Category category, LocalDate purchaseDate, String vendor) {
        return new OneTimeExpense(title, amount, currency, category, purchaseDate, vendor);
    }
}
