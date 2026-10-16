package com.subguard.util;

import com.subguard.pattern.singleton.AppConfigManager;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Uygulama genelinde Türkçe (TR) ve İngilizce (EN) yerelleştirme, tarih ve sayı/para
 * biçimlendirme altyapısını sağlayan merkezi yardımcı sınıf.
 * Dil seçimi para birimini değiştirmez; yalnızca arayüz metinlerini ve yerel biçimlendirmeyi yönetir.
 */
public final class I18n {

    private static final Map<String, String> TR = new HashMap<>();
    private static final Map<String, String> EN = new HashMap<>();

    static {
        // Hesap Türleri ve Açılış Ekranı
        put("account.type.personal", "Kişisel Kullanım", "Personal Use");
        put("account.type.company", "Şirket Yönetimi", "Company Management");
        put("welcome.title", "Aboneliklerini yönetmenin daha kolay yolu.", "An easier way to manage your subscriptions.");
        put("welcome.subtitle", "Kişisel aboneliklerini takip et veya şirketinin aboneliklerini profesyonelce yönet.",
                "Track your personal subscriptions or professionally manage your company's subscriptions.");

        put("welcome.personal.title", "Kişisel Kullanım", "Personal Use");
        put("welcome.personal.desc", "Kendi aboneliklerini, ödeme tarihlerini ve aylık harcamalarını kolayca takip et.",
                "Easily track your own subscriptions, payment dates, and monthly expenses.");
        put("welcome.personal.b1", "•  Kişisel abonelik listesi", "•  Personal subscription list");
        put("welcome.personal.b2", "•  Aylık ve yıllık maliyet özeti", "•  Monthly and annual cost summary");
        put("welcome.personal.b3", "•  Yaklaşan ödeme tarihleri", "•  Upcoming payment dates");
        put("welcome.personal.b4", "•  İptal planlama ve hatırlatıcılar", "•  Cancellation planning and reminders");
        put("welcome.personal.b5", "•  Basit abonelik düzenleme", "•  Simple subscription editing");
        put("welcome.personal.cta", "Kişisel Hesap Oluştur", "Create Personal Account");

        put("welcome.company.title", "Şirket Yönetimi", "Company Management");
        put("welcome.company.desc", "Şirketinin aboneliklerini, lisanslarını, maliyetlerini ve yenileme süreçlerini tek yerden yönet.",
                "Manage your company's subscriptions, licenses, costs, and renewal workflows from one place.");
        put("welcome.company.b1", "•  Şirket abonelikleri ve sağlayıcı takibi", "•  Company subscriptions and vendor tracking");
        put("welcome.company.b2", "•  Lisans koltuk sayısı ve maliyet takibi", "•  License seat count and cost tracking");
        put("welcome.company.b3", "•  Şirketin ihtiyaçlarına uygun raporlama", "•  Business-tailored cost reporting");
        put("welcome.company.b4", "•  Ekip veya departman bazlı sınıflandırma", "•  Team or department-based classification");
        put("welcome.company.b5", "•  İptal, yenileme ve hatırlatıcı yönetimi", "•  Cancellation, renewal, and reminder management");
        put("welcome.company.cta", "Şirket Hesabı Oluştur", "Create Company Account");

        put("welcome.existing.title", "Mevcut Hesaba Giriş Yap veya Çalışma Alanı Seç", "Sign In to Existing Account or Select Workspace");
        put("welcome.login.btn", "Giriş Yap", "Sign In");
        put("welcome.password.label", "Parola:", "Password:");
        put("welcome.account.select", "Kayıtlı Hesap / Çalışma Alanı:", "Saved Account / Workspace:");
        put("welcome.remember", "Bu cihazda oturumu açık tut", "Keep me signed in on this device");

        // Navigasyon — Kişisel
        put("nav.personal.overview", "Genel Bakış", "Overview");
        put("nav.personal.subs", "Aboneliklerim", "My Subscriptions");
        put("nav.personal.payments", "Ödemeler ve Hatırlatıcılar", "Payments & Reminders");
        put("nav.personal.settings", "Ayarlar", "Settings");

        // Navigasyon — Şirket
        put("nav.company.overview", "Genel Bakış", "Overview");
        put("nav.company.subs", "Abonelikler", "Subscriptions");
        put("nav.company.licenses", "Lisanslar ve Kullanımlar", "Licenses & Usage");
        put("nav.company.reports", "Maliyetler ve Raporlar", "Costs & Reports");
        put("nav.company.renewals", "Yenilemeler ve Hatırlatıcılar", "Renewals & Reminders");
        put("nav.company.settings", "Ayarlar", "Settings");

        // Ortak Butonlar ve Başlıklar
        put("btn.add.personal", "+ Abonelik Ekle", "+ Add Subscription");
        put("btn.add.company", "+ Şirket Aboneliği / Gider Ekle", "+ Add Company Subscription / Expense");
        put("btn.scan.invoices", "Fatura & Ekstre Tara", "Scan Invoices & Statements");
        put("btn.hunter", "Fatura & Ekstre Tara", "Scan Invoices & Statements");
        put("btn.edit", "Düzenle", "Edit");
        put("btn.toggle", "Duraklat / Aktif", "Pause / Resume");
        put("btn.cancel.plan", "İptal Planla / Hatırlatıcı", "Plan Cancellation / Reminder");
        put("btn.annual", "Yıllığa Geçir (%17)", "Switch to Annual (17%)");
        put("btn.delete", "Sil", "Delete");
        put("btn.settings", "Ayarlar", "Settings");
        put("btn.switch.workspace", "Hesap Değiştir", "Switch Account");

        // Tablo Sütunları
        put("col.id", "ID", "ID");
        put("col.title", "Abonelik Adı", "Subscription Name");
        put("col.type", "Periyot", "Billing Cycle");
        put("col.category", "Kategori", "Category");
        put("col.department", "Departman", "Department");
        put("col.licenses", "Lisans (Dolu/Top.)", "Licenses (Used/Total)");
        put("col.amount", "Tutar", "Amount");
        put("col.monthly.try", "Aylık Maliyet (₺)", "Monthly Cost (₺)");
        put("col.next.payment", "Sonraki Ödeme / İptal", "Next Payment / Cancel");
        put("col.account", "Hesap / Sağlayıcı", "Account / Vendor");
        put("col.status", "Durum", "Status");

        // Durumlar
        put("status.active", "Aktif", "Active");
        put("status.paused", "Pasif", "Paused");
        put("status.cancel.planned", "İptal Planlandı", "Cancel Planned");
        put("status.onetime", "Tek Seferlik", "One-Time");
        put("filter.all.categories", "Tüm Kategoriler", "All Categories");
        put("filter.all.statuses", "Tümü", "All");
        put("search.placeholder", "Abonelik adı, e-posta veya sağlayıcı ara...", "Search subscription, email, or vendor...");

        // KPI Kartları
        put("kpi.monthly.title", "TAHMİNİ AYLIK MALİYET", "ESTIMATED MONTHLY COST");
        put("kpi.annual.sub", "Yıllık Tahmini: ", "Estimated Annual: ");
        put("kpi.budget.title", "BÜTÇE DURUMU", "BUDGET STATUS");
        put("kpi.active.title.personal", "AKTİF ABONELİKLERİM", "ACTIVE SUBSCRIPTIONS");
        put("kpi.active.title.company", "AKTİF ABONELİK & LİSANS", "ACTIVE SUBS & LICENSES");
        put("kpi.upcoming.title", "YAKLAŞAN ÖDEMELER", "UPCOMING PAYMENTS");
        put("kpi.cancel.title", "PLANLANMIŞ İPTALLER", "PLANNED CANCELLATIONS");
    }

    private I18n() {
    }

    private static void put(String key, String trText, String enText) {
        TR.put(key, trText);
        EN.put(key, enText);
    }

    public static boolean isEnglish() {
        return "en".equalsIgnoreCase(AppConfigManager.getInstance().getLanguageCode());
    }

    public static Locale getLocale() {
        return isEnglish() ? Locale.US : new Locale("tr", "TR");
    }

    public static String t(String keyOrTr, String fallbackOrEn) {
        if (TR.containsKey(keyOrTr)) {
            return isEnglish() ? EN.getOrDefault(keyOrTr, fallbackOrEn) : TR.getOrDefault(keyOrTr, fallbackOrEn);
        }
        return isEnglish() ? fallbackOrEn : keyOrTr;
    }

    public static String trEn(String trText, String enText) {
        return isEnglish() ? enText : trText;
    }

    public static String formatDate(LocalDate date) {
        if (date == null) {
            return "-";
        }
        DateTimeFormatter fmt = isEnglish()
                ? DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US)
                : DateTimeFormatter.ofPattern("dd.MM.yyyy", new Locale("tr", "TR"));
        return date.format(fmt);
    }

    public static String formatAmount(BigDecimal amount, String symbol) {
        if (amount == null) {
            return "0.00 " + symbol;
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(getLocale());
        DecimalFormat df = new DecimalFormat("#,##0.00", symbols);
        return df.format(amount) + " " + symbol;
    }

    public static String formatCurrency(double amount, String symbol) {
        return formatAmount(BigDecimal.valueOf(amount), symbol);
    }
}
