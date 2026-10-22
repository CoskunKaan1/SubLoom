package com.subguard.model;

import com.subguard.util.I18n;
import javafx.scene.paint.Color;

/**
 * Harcama ve abonelik kategorilerini ve grafik renklerini temsil eden Enum sınıfı.
 */
public enum Category {
    STREAMING(
            "Dijital Yayın & Medya", "Streaming & Media",
            "Streaming & Medien", "Streaming & Médias", "Streaming y Medios", "Стриминг и медиа",
            Color.rgb(239, 68, 68)),
    SOFTWARE(
            "Yazılım & Geliştirme", "Software & SaaS",
            "Software & SaaS", "Logiciels & SaaS", "Software y SaaS", "ПО и разработка",
            Color.rgb(59, 130, 246)),
    CLOUD(
            "Bulut Depolama", "Cloud Storage",
            "Cloud-Speicher", "Stockage Cloud", "Almacenamiento en la Nube", "Облачное хранилище",
            Color.rgb(16, 185, 129)),
    GAMING(
            "Oyun & Eğlence", "Gaming & Entertainment",
            "Gaming & Unterhaltung", "Jeux & Divertissement", "Juegos y Entretenimiento", "Игры и развлечения",
            Color.rgb(139, 92, 246)),
    EDUCATION(
            "Eğitim & Akademik", "Education & Training",
            "Bildung & Training", "Éducation & Formation", "Educación y Formación", "Образование",
            Color.rgb(245, 158, 11)),
    UTILITY(
            "Fatura & İletişim", "Utilities & Telecom",
            "Nebenkosten & Telekom", "Services & Télécoms", "Servicios y Telecom", "Связь и услуги",
            Color.rgb(6, 182, 212)),
    OTHER(
            "Diğer", "Other",
            "Sonstiges", "Autre", "Otros", "Другое",
            Color.rgb(156, 163, 175));

    private final String trName;
    private final String enName;
    private final String deName;
    private final String frName;
    private final String esName;
    private final String ruName;
    private final Color chartColor;

    Category(String trName, String enName, String deName, String frName, String esName, String ruName, Color chartColor) {
        this.trName = trName;
        this.enName = enName;
        this.deName = deName;
        this.frName = frName;
        this.esName = esName;
        this.ruName = ruName;
        this.chartColor = chartColor;
    }

    public String getDisplayName() {
        return switch (I18n.getLanguageCode()) {
            case "en" -> enName;
            case "de" -> deName;
            case "fr" -> frName;
            case "es" -> esName;
            case "ru" -> ruName;
            default -> trName;
        };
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
