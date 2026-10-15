package tr.edu.marmara.blm2005.subguard.model;

import java.awt.Color;

/**
 * Harcama ve abonelik kategorilerini ve grafik renklerini temsil eden Enum sınıfı.
 */
public enum Category {
    STREAMING("Dijital Yayın & Medya", new Color(239, 68, 68)),
    SOFTWARE("Yazılım & Geliştirme", new Color(59, 130, 246)),
    CLOUD("Bulut Depolama", new Color(16, 185, 129)),
    GAMING("Oyun & Eğlence", new Color(139, 92, 246)),
    EDUCATION("Eğitim & Akademik", new Color(245, 158, 11)),
    UTILITY("Fatura & İletişim", new Color(6, 182, 212)),
    OTHER("Diğer", new Color(156, 163, 175));

    private final String displayName;
    private final Color chartColor;

    Category(String displayName, Color chartColor) {
        this.displayName = displayName;
        this.chartColor = chartColor;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Color getChartColor() {
        return chartColor;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
