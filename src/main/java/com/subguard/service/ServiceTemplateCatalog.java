package com.subguard.service;

import com.subguard.model.AccountType;
import com.subguard.model.BillingCycle;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.ServicePreset;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Adım 3: Kullanıcının sıfırdan veri girmek yerine tek tıkla seçebileceği
 * hazır Türkiye ve Global dijital servis şablonu kataloğu.
 * Bireysel (PERSONAL) ve Şirket (COMPANY) hesap türlerine göre özelleştirilmiş şablon listesi sunar;
 * şirket planında öğrenci planları kesinlikle yer almaz.
 */
public final class ServiceTemplateCatalog {

    private static final List<ServicePreset> PRESETS = new ArrayList<>();
    private static final List<ServicePreset> COMPANY_PRESETS = new ArrayList<>();

    static {
        // Bireysel & Genel Dijital Yayın / Medya
        PRESETS.add(new ServicePreset("Netflix", "Temel Plan", new BigDecimal("149.99"), Currency.TRY, Category.STREAMING, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("Netflix", "Standart Plan", new BigDecimal("229.99"), Currency.TRY, Category.STREAMING, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("Netflix", "Özel 4K Plan", new BigDecimal("299.99"), Currency.TRY, Category.STREAMING, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("Spotify", "Bireysel", new BigDecimal("59.99"), Currency.TRY, Category.STREAMING, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("Spotify", "Duo", new BigDecimal("79.99"), Currency.TRY, Category.STREAMING, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("Spotify", "Öğrenci", new BigDecimal("32.99"), Currency.TRY, Category.STREAMING, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("YouTube Premium", "Bireysel", new BigDecimal("57.99"), Currency.TRY, Category.STREAMING, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("YouTube Premium", "Öğrenci", new BigDecimal("37.99"), Currency.TRY, Category.STREAMING, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("Amazon Prime", "Türkiye Üyeliği", new BigDecimal("39.00"), Currency.TRY, Category.STREAMING, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("Disney+", "Yıllık Üyelik", new BigDecimal("1649.00"), Currency.TRY, Category.STREAMING, BillingCycle.ANNUAL));

        // Yazılım & Yapay Zeka
        PRESETS.add(new ServicePreset("Google AI Pro", "Gemini Advanced (2 TB)", new BigDecimal("719.99"), Currency.TRY, Category.CLOUD, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("ChatGPT Plus", "OpenAI Pro", new BigDecimal("20.00"), Currency.USD, Category.SOFTWARE, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("Claude Pro", "Anthropic", new BigDecimal("20.00"), Currency.USD, Category.SOFTWARE, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("GitHub Copilot", "Individual", new BigDecimal("10.00"), Currency.USD, Category.SOFTWARE, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("GitHub Copilot", "Yıllık Plan", new BigDecimal("100.00"), Currency.USD, Category.SOFTWARE, BillingCycle.ANNUAL));
        PRESETS.add(new ServicePreset("JetBrains", "All Products Pack", new BigDecimal("120.00"), Currency.EUR, Category.SOFTWARE, BillingCycle.ANNUAL));
        PRESETS.add(new ServicePreset("Adobe Creative Cloud", "Fotoğrafçılık Planı", new BigDecimal("329.00"), Currency.TRY, Category.SOFTWARE, BillingCycle.MONTHLY));

        // Bulut Depolama
        PRESETS.add(new ServicePreset("Google One", "100 GB (Aylık)", new BigDecimal("49.99"), Currency.TRY, Category.CLOUD, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("Google One", "2 TB (Aylık)", new BigDecimal("199.99"), Currency.TRY, Category.CLOUD, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("Google One", "100 GB (Yıllık)", new BigDecimal("499.99"), Currency.TRY, Category.CLOUD, BillingCycle.ANNUAL));
        PRESETS.add(new ServicePreset("Apple iCloud+", "50 GB", new BigDecimal("12.99"), Currency.TRY, Category.CLOUD, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("Apple iCloud+", "200 GB", new BigDecimal("39.99"), Currency.TRY, Category.CLOUD, BillingCycle.MONTHLY));

        // Oyun & Eğlence
        PRESETS.add(new ServicePreset("Xbox Game Pass", "PC Game Pass", new BigDecimal("159.00"), Currency.TRY, Category.GAMING, BillingCycle.MONTHLY));
        PRESETS.add(new ServicePreset("PlayStation Plus", "Deluxe (Yıllık)", new BigDecimal("2740.00"), Currency.TRY, Category.GAMING, BillingCycle.ANNUAL));
        PRESETS.add(new ServicePreset("Discord Nitro", "Aylık", new BigDecimal("104.99"), Currency.TRY, Category.GAMING, BillingCycle.MONTHLY));

        // Alışveriş & Fatura
        PRESETS.add(new ServicePreset("Hepsiburada Premium", "Aylık", new BigDecimal("39.90"), Currency.TRY, Category.UTILITY, BillingCycle.MONTHLY));

        // Şirket Yönetimi (COMPANY) Özel Kurumsal Şablonlar (Öğrenci planları kesinlikle içermez)
        COMPANY_PRESETS.add(new ServicePreset("GitHub Team & Copilot", "Kurumsal Ekip", new BigDecimal("190.00"), Currency.USD, Category.SOFTWARE, BillingCycle.MONTHLY));
        COMPANY_PRESETS.add(new ServicePreset("JetBrains", "All Products Pack (Kurumsal)", new BigDecimal("289.00"), Currency.EUR, Category.SOFTWARE, BillingCycle.ANNUAL));
        COMPANY_PRESETS.add(new ServicePreset("Figma", "Organization Plan", new BigDecimal("45.00"), Currency.EUR, Category.SOFTWARE, BillingCycle.MONTHLY));
        COMPANY_PRESETS.add(new ServicePreset("Google Workspace", "Business Standard", new BigDecimal("14.00"), Currency.USD, Category.CLOUD, BillingCycle.MONTHLY));
        COMPANY_PRESETS.add(new ServicePreset("Google AI Pro", "Gemini Business / 2 TB", new BigDecimal("719.99"), Currency.TRY, Category.CLOUD, BillingCycle.MONTHLY));
        COMPANY_PRESETS.add(new ServicePreset("Slack", "Pro Ekip Planı", new BigDecimal("87.50"), Currency.USD, Category.SOFTWARE, BillingCycle.MONTHLY));
        COMPANY_PRESETS.add(new ServicePreset("Microsoft 365", "Business Standard", new BigDecimal("12.50"), Currency.USD, Category.SOFTWARE, BillingCycle.MONTHLY));
        COMPANY_PRESETS.add(new ServicePreset("ChatGPT Team", "OpenAI Kurumsal", new BigDecimal("30.00"), Currency.USD, Category.SOFTWARE, BillingCycle.MONTHLY));
        COMPANY_PRESETS.add(new ServicePreset("Claude Team", "Anthropic Kurumsal", new BigDecimal("30.00"), Currency.USD, Category.SOFTWARE, BillingCycle.MONTHLY));
        COMPANY_PRESETS.add(new ServicePreset("Adobe Creative Cloud", "Teams All Apps", new BigDecimal("89.99"), Currency.USD, Category.SOFTWARE, BillingCycle.MONTHLY));
        COMPANY_PRESETS.add(new ServicePreset("AWS Cloud", "Aylık Sunucu & Altyapı", new BigDecimal("250.00"), Currency.USD, Category.CLOUD, BillingCycle.MONTHLY));
        COMPANY_PRESETS.add(new ServicePreset("Notion", "Plus / Business", new BigDecimal("18.00"), Currency.USD, Category.SOFTWARE, BillingCycle.MONTHLY));
        COMPANY_PRESETS.add(new ServicePreset("Zoom", "Pro Yıllık Lisans", new BigDecimal("159.90"), Currency.USD, Category.SOFTWARE, BillingCycle.ANNUAL));
    }

    private ServiceTemplateCatalog() {
    }

    public static List<ServicePreset> getAllPresets() {
        return Collections.unmodifiableList(PRESETS);
    }

    /**
     * Hesap türüne göre uygun şablonları döndürür.
     * Şirket (COMPANY) planında kurumsal yazılım/bulut şablonları döner ve öğrenci planları kesinlikle gösterilmez.
     */
    public static List<ServicePreset> getPresetsForAccountType(AccountType accountType) {
        if (accountType == AccountType.COMPANY) {
            return Collections.unmodifiableList(COMPANY_PRESETS);
        }
        return Collections.unmodifiableList(PRESETS);
    }

    /**
     * Verilen kayıt başlığına göre katalogdaki en uygun şablonu bulur.
     */
    public static ServicePreset findMatchingPreset(String title) {
        if (title == null || title.isBlank()) {
            return null;
        }
        String normalized = title.trim().toLowerCase(java.util.Locale.ROOT);
        for (ServicePreset preset : PRESETS) {
            if (normalized.equals(preset.getFullTitle().toLowerCase(java.util.Locale.ROOT))) {
                return preset;
            }
        }
        // A provider name alone does not identify a plan when several exist.
        List<ServicePreset> matches = PRESETS.stream()
                .filter(p -> normalized.equals(p.getServiceName().toLowerCase(java.util.Locale.ROOT)))
                .toList();
        if (matches.size() == 1) {
            return matches.get(0);
        }
        return null;
    }

    /**
     * Sağlayıcının resmi hesap/iptal yönetimi sayfasının bağlantısını döndürür.
     */
    public static String getOfficialCancellationUrl(String title) {
        if (title == null || title.isBlank()) {
            return null;
        }
        String lower = title.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("netflix")) return "https://www.netflix.com/youraccount";
        if (lower.contains("spotify")) return "https://www.spotify.com/account/subscription/";
        if (lower.contains("youtube")) return "https://www.youtube.com/paid_memberships";
        if (lower.contains("amazon")) return "https://www.amazon.com.tr/mc";
        if (lower.contains("disney")) return "https://www.disneyplus.com/account/subscription";
        if (lower.contains("chatgpt") || lower.contains("openai")) return "https://chatgpt.com/#settings/Subscription";
        if (lower.contains("github")) return "https://github.com/settings/billing";
        if (lower.contains("jetbrains")) return "https://account.jetbrains.com/licenses";
        if (lower.contains("adobe")) return "https://account.adobe.com/plans";
        if (lower.contains("icloud") || lower.contains("apple")) return "https://support.apple.com/tr-tr/HT202039";
        if (lower.contains("google")) return "https://one.google.com/settings";
        if (lower.contains("xbox") || lower.contains("microsoft")) return "https://account.microsoft.com/services";
        if (lower.contains("playstation")) return "https://store.playstation.com/";
        if (lower.contains("discord")) return "https://discord.com/app";
        if (lower.contains("hepsiburada")) return "https://www.hepsiburada.com/premium";
        return null;
    }
}
