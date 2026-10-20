package com.subguard.model;

import com.subguard.util.I18n;

/**
 * Ödeme periyotlarını belirten Enum sınıfı.
 */
public enum BillingCycle {
    MONTHLY("Aylık Abonelik", "Monthly Subscription", "Monatliches Abo", "Abonnement Mensuel", "Suscripción Mensual", "Ежемесячная подписка", 1),
    ANNUAL("Yıllık Abonelik", "Annual Subscription", "Jährliches Abo", "Abonnement Annuel", "Suscripción Anual", "Годовая подписка", 12),
    ONE_TIME("Tek Seferlik Gider", "One-Time Expense", "Einmalige Ausgabe", "Dépense Unique", "Gasto Único", "Разовый расход", 0);

    private final String trLabel;
    private final String enLabel;
    private final String deLabel;
    private final String frLabel;
    private final String esLabel;
    private final String ruLabel;
    private final int periodInMonths;

    BillingCycle(String trLabel, String enLabel, String deLabel, String frLabel, String esLabel, String ruLabel, int periodInMonths) {
        this.trLabel = trLabel;
        this.enLabel = enLabel;
        this.deLabel = deLabel;
        this.frLabel = frLabel;
        this.esLabel = esLabel;
        this.ruLabel = ruLabel;
        this.periodInMonths = periodInMonths;
    }

    public String getLabel() {
        return switch (I18n.getLanguageCode()) {
            case "en" -> enLabel;
            case "de" -> deLabel;
            case "fr" -> frLabel;
            case "es" -> esLabel;
            case "ru" -> ruLabel;
            default -> trLabel;
        };
    }

    public int getPeriodInMonths() {
        return periodInMonths;
    }

    @Override
    public String toString() {
        return getLabel();
    }
}
