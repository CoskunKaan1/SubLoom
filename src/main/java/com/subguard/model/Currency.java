package com.subguard.model;

import com.subguard.util.I18n;

/**
 * Desteklenen para birimlerini ve sembollerini tutan Enum sınıfı.
 */
public enum Currency {
    TRY("₺", "Türk Lirası", "Turkish Lira"),
    USD("$", "ABD Doları", "US Dollar"),
    EUR("€", "Euro", "Euro"),
    GBP("£", "İngiliz Sterlini", "British Pound"),
    CHF("CHF", "İsviçre Frangı", "Swiss Franc"),
    CAD("C$", "Kanada Doları", "Canadian Dollar"),
    AUD("A$", "Avustralya Doları", "Australian Dollar"),
    JPY("¥", "Japon Yeni", "Japanese Yen"),
    CNY("¥", "Çin Yuanı", "Chinese Yuan"),
    SAR("﷼", "Suudi Arabistan Riyali", "Saudi Riyal"),
    SEK("kr", "İsveç Kronu", "Swedish Krona"),
    RUB("₽", "Rus Rublesi", "Russian Ruble");

    private final String symbol;
    private final String trDescription;
    private final String enDescription;

    Currency(String symbol, String trDescription, String enDescription) {
        this.symbol = symbol;
        this.trDescription = trDescription;
        this.enDescription = enDescription;
    }

    public String getSymbol() {
        return symbol;
    }

    public String getDescription() {
        return I18n.trEn(trDescription, enDescription);
    }
}
