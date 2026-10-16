package com.subguard.model;

import com.subguard.util.I18n;

/**
 * Ödeme periyotlarını belirten Enum sınıfı.
 */
public enum BillingCycle {
    MONTHLY("Aylık Abonelik", "Monthly Subscription", 1),
    ANNUAL("Yıllık Abonelik", "Annual Subscription", 12),
    ONE_TIME("Tek Seferlik Gider", "One-Time Expense", 0);

    private final String trLabel;
    private final String enLabel;
    private final int periodInMonths;

    BillingCycle(String trLabel, String enLabel, int periodInMonths) {
        this.trLabel = trLabel;
        this.enLabel = enLabel;
        this.periodInMonths = periodInMonths;
    }

    public String getLabel() {
        return I18n.isEnglish() ? enLabel : trLabel;
    }

    public int getPeriodInMonths() {
        return periodInMonths;
    }

    @Override
    public String toString() {
        return getLabel();
    }
}
