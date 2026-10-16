package com.subguard.model;

import com.subguard.util.I18n;

import java.awt.Color;

/**
 * Harcama ve abonelik kategorilerini ve grafik renklerini temsil eden Enum sınıfı.
 */
public enum Category {
    STREAMING("Dijital Yayın & Medya", "Streaming & Media", new Color(239, 68, 68)),
    SOFTWARE("Yazılım & Geliştirme", "Software & SaaS", new Color(59, 130, 246)),
    CLOUD("Bulut Depolama", "Cloud Storage", new Color(16, 185, 129)),
    GAMING("Oyun & Eğlence", "Gaming & Entertainment", new Color(139, 92, 246)),
    EDUCATION("Eğitim & Akademik", "Education & Training", new Color(245, 158, 11)),
    UTILITY("Fatura & İletişim", "Utilities & Telecom", new Color(6, 182, 212)),
    OTHER("Diğer", "Other", new Color(156, 163, 175));

    private final String trName;
    private final String enName;
    private final Color chartColor;

    Category(String trName, String enName, Color chartColor) {
        this.trName = trName;
        this.enName = enName;
        this.chartColor = chartColor;
    }

    public String getDisplayName() {
        return I18n.isEnglish() ? enName : trName;
    }

    public String getLocalizedName() {
        return getDisplayName();
    }

    public Color getChartColor() {
        return chartColor;
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}
