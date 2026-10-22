package com.subguard.service;

import com.subguard.model.AccountType;
import com.subguard.model.BillingCycle;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.ServicePreset;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Kullanıcının sıfırdan veri girmek yerine tek tıkla seçebileceği
 * hazır Türkiye ve Global dijital servis şablonu kataloğu.
 * Bireysel (PERSONAL) ve Şirket (COMPANY) hesap türlerine göre özelleştirilmiş şablon listesi sunar;
 * şirket planında öğrenci planları kesinlikle yer almaz.
 * Ayrıca aynı servis ve paket seviyesi için gerçek aylık-yıllık plan karşılıklarını eşleştirir.
 */
public final class ServiceTemplateCatalog {

    private static final List<ServicePreset> PRESETS = new ArrayList<>();
    private static final List<ServicePreset> COMPANY_PRESETS = new ArrayList<>();
    private static final List<AnnualPlanMapping> ANNUAL_PLAN_MAPPINGS = new ArrayList<>();

    /**
     * Aynı servisin belirli bir paket/lisans seviyesi için doğrulanmış aylık ve yıllık katalog fiyat eşleşmesi.
     */
    public record AnnualPlanMapping(
            String serviceName,
            String monthlyPlanKeyword,
            String annualPlanName,
            BigDecimal referenceMonthlyAmount,
            BigDecimal catalogAnnualAmount,
            Currency currency,
            Category category,
            boolean defaultTierForGenericServiceName
    ) {
        public BigDecimal calculateDiscountPercent() {
            return calculateRealDiscountPercent();
        }

        public BigDecimal calculateRealDiscountPercent() {
            BigDecimal annualFromMonthly = referenceMonthlyAmount.multiply(new BigDecimal("12"));
            if (annualFromMonthly.compareTo(BigDecimal.ZERO) <= 0
                    || catalogAnnualAmount.compareTo(annualFromMonthly) >= 0) {
                return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            }
            return annualFromMonthly.subtract(catalogAnnualAmount)
                    .multiply(new BigDecimal("100"))
                    .divide(annualFromMonthly, 2, RoundingMode.HALF_UP);
        }
    }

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

        // Doğrulanmış Aylık -> Yıllık Katalog Plan Eşleşmeleri (Aynı paket/lisans seviyesinde)
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "GitHub Copilot", "individual", "Yıllık Plan",
                new BigDecimal("10.00"), new BigDecimal("100.00"), Currency.USD, Category.SOFTWARE, true));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "Google One", "100 gb", "100 GB (Yıllık)",
                new BigDecimal("49.99"), new BigDecimal("499.99"), Currency.TRY, Category.CLOUD, false));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "Disney+", "aylık", "Yıllık Üyelik",
                new BigDecimal("164.90"), new BigDecimal("1649.00"), Currency.TRY, Category.STREAMING, true));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "Netflix", "standart", "Standart Yıllık Plan",
                new BigDecimal("229.99"), new BigDecimal("2299.90"), Currency.TRY, Category.STREAMING, true));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "Netflix", "temel", "Temel Yıllık Plan",
                new BigDecimal("149.99"), new BigDecimal("1499.90"), Currency.TRY, Category.STREAMING, false));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "Netflix", "4k", "Özel 4K Yıllık Plan",
                new BigDecimal("299.99"), new BigDecimal("2999.90"), Currency.TRY, Category.STREAMING, false));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "Spotify", "bireysel", "Bireysel Yıllık Plan",
                new BigDecimal("59.99"), new BigDecimal("599.90"), Currency.TRY, Category.STREAMING, true));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "YouTube Premium", "bireysel", "Bireysel Yıllık Plan",
                new BigDecimal("57.99"), new BigDecimal("579.99"), Currency.TRY, Category.STREAMING, true));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "Amazon Prime", "türkiye", "Yıllık Prime Üyeliği",
                new BigDecimal("39.00"), new BigDecimal("390.00"), Currency.TRY, Category.STREAMING, true));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "Discord Nitro", "aylık", "Yıllık Nitro",
                new BigDecimal("104.99"), new BigDecimal("1049.90"), Currency.TRY, Category.GAMING, true));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "Hepsiburada Premium", "aylık", "Yıllık Premium",
                new BigDecimal("39.90"), new BigDecimal("359.90"), Currency.TRY, Category.UTILITY, true));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "Slack", "pro", "Pro Yıllık Ekip Planı",
                new BigDecimal("87.50"), new BigDecimal("870.00"), Currency.USD, Category.SOFTWARE, true));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "Microsoft 365", "business standard", "Business Standard (Yıllık)",
                new BigDecimal("12.50"), new BigDecimal("120.00"), Currency.USD, Category.SOFTWARE, true));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "Notion", "plus", "Plus / Business (Yıllık)",
                new BigDecimal("18.00"), new BigDecimal("180.00"), Currency.USD, Category.SOFTWARE, true));
        ANNUAL_PLAN_MAPPINGS.add(new AnnualPlanMapping(
                "ChatGPT Team", "kurumsal", "OpenAI Kurumsal (Yıllık)",
                new BigDecimal("30.00"), new BigDecimal("300.00"), Currency.USD, Category.SOFTWARE, true));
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
        String normalized = title.trim().toLowerCase(Locale.ROOT);
        for (ServicePreset preset : PRESETS) {
            if (normalized.equals(preset.getFullTitle().toLowerCase(Locale.ROOT))) {
                return preset;
            }
        }
        // A provider name alone does not identify a plan when several exist.
        List<ServicePreset> matches = PRESETS.stream()
                .filter(p -> normalized.equals(p.getServiceName().toLowerCase(Locale.ROOT)))
                .toList();
        if (matches.size() == 1) {
            return matches.get(0);
        }
        return null;
    }

    /**
     * Verilen aylık abonelik için katalogda aynı servis ve aynı paket seviyesine ait
     * gerçek bir yıllık plan karşılığı varsa döndürür.
     * Farklı paket/kapasite/lisans seviyelerini (ör. Google One 2 TB ile 100 GB veya Spotify Duo ile Bireysel)
     * birbirine karıştırmaz; eşleşme yoksa Optional.empty() döner.
     */
    public static Optional<AnnualPlanMapping> findAnnualPlanMapping(MonthlySubscription monthly) {
        if (monthly == null || monthly.getTitle() == null || monthly.getTitle().isBlank()) {
            return Optional.empty();
        }
        String rawTitle = monthly.getTitle().trim();
        String normTitle = rawTitle.toLowerCase(Locale.ROOT);

        // Açıkça farklı bir alt paket/kapasite belirtilmişse ve o paketin yıllık karşılığı yoksa reddet
        if (normTitle.contains("2 tb") || normTitle.contains("200 gb") || normTitle.contains("50 gb")
                || normTitle.contains("duo") || normTitle.contains("öğrenci") || normTitle.contains("ogrenci")
                || normTitle.contains("student")) {
            return Optional.empty();
        }

        // 1. Önce hem servis adı hem de paket seviyesi anahtar kelimesi eşleşen planı ara
        for (AnnualPlanMapping mapping : ANNUAL_PLAN_MAPPINGS) {
            String svcLower = mapping.serviceName().toLowerCase(Locale.ROOT);
            if (normTitle.startsWith(svcLower) && normTitle.contains(mapping.monthlyPlanKeyword())) {
                return Optional.of(mapping);
            }
        }

        // 2. Başlık tam olarak servis adına eşitse (ör. "GitHub Copilot", "Netflix", "Disney+", "Spotify")
        // ve bu servis için varsayılan/standart yıllık plan eşleşmesi tanımlıysa onu döndür
        for (AnnualPlanMapping mapping : ANNUAL_PLAN_MAPPINGS) {
            String svcLower = mapping.serviceName().toLowerCase(Locale.ROOT);
            if (mapping.defaultTierForGenericServiceName() && normTitle.equals(svcLower)) {
                return Optional.of(mapping);
            }
        }

        return Optional.empty();
    }

    /**
     * Sağlayıcının resmi hesap/iptal yönetimi sayfasının bağlantısını döndürür.
     */
    public static String getOfficialCancellationUrl(String title) {
        if (title == null || title.isBlank()) {
            return null;
        }
        String lower = title.toLowerCase(Locale.ROOT);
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

    public static final List<String> CORPORATE_DEPARTMENTS = List.of(
            "Mühendislik",
            "Ar-Ge & Yapay Zeka",
            "Tasarım & Ürün",
            "BT & Bulut Altyapı",
            "Pazarlama & Satış",
            "Finans & Muhasebe",
            "Operasyon & İdari",
            "İK & Eğitim",
            "Genel Yönetim",
            "Genel"
    );

    /**
     * Servis adına ve kategorisine göre akıllı kurumsal departman önerisi döner.
     */
    public static String suggestDepartmentForService(String serviceTitle, Category category) {
        if (serviceTitle != null && !serviceTitle.isBlank()) {
            String lower = serviceTitle.trim().toLowerCase(java.util.Locale.ROOT);
            if (lower.contains("jetbrains") || lower.contains("intellij") || lower.contains("github")
                    || lower.contains("gitlab") || lower.contains("docker") || lower.contains("postman")
                    || lower.contains("vercel") || lower.contains("sentry") || lower.contains("linear")
                    || lower.contains("jira") || lower.contains("cursor") || lower.contains("copilot")) {
                return "Mühendislik";
            }
            if (lower.contains("chatgpt") || lower.contains("openai") || lower.contains("claude")
                    || lower.contains("anthropic") || lower.contains("google ai") || lower.contains("gemini")
                    || lower.contains("perplexity") || lower.contains("midjourney")) {
                return "Ar-Ge & Yapay Zeka";
            }
            if (lower.contains("figma") || lower.contains("adobe") || lower.contains("canva")
                    || lower.contains("miro") || lower.contains("framer") || lower.contains("sketch")) {
                return "Tasarım & Ürün";
            }
            if (lower.contains("aws") || lower.contains("amazon web") || lower.contains("azure")
                    || lower.contains("google cloud") || lower.contains("cloudflare") || lower.contains("digitalocean")
                    || lower.contains("google one") || lower.contains("icloud") || lower.contains("dropbox")
                    || lower.contains("onedrive")) {
                return "BT & Bulut Altyapı";
            }
            if (lower.contains("hubspot") || lower.contains("mailchimp") || lower.contains("semrush")
                    || lower.contains("ahrefs") || lower.contains("linkedin") || lower.contains("salesforce")) {
                return "Pazarlama & Satış";
            }
            if (lower.contains("slack") || lower.contains("zoom") || lower.contains("microsoft 365")
                    || lower.contains("google workspace") || lower.contains("notion") || lower.contains("asana")
                    || lower.contains("trello") || lower.contains("monday") || lower.contains("uber")) {
                return "Operasyon & İdari";
            }
            if (lower.contains("udemy") || lower.contains("coursera") || lower.contains("pluralsight")) {
                return "İK & Eğitim";
            }
        }
        if (category != null) {
            return switch (category) {
                case SOFTWARE -> "Mühendislik";
                case CLOUD -> "BT & Bulut Altyapı";
                case EDUCATION -> "İK & Eğitim";
                case UTILITY -> "Operasyon & İdari";
                case STREAMING, GAMING, OTHER -> "Genel Yönetim";
            };
        }
        return "Genel";
    }
}
