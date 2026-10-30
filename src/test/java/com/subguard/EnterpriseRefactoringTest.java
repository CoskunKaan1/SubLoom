package com.subguard;

import com.subguard.exception.CurrencyConversionException;
import com.subguard.model.AnnualSubscription;
import com.subguard.model.AuditLogEntry;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.DepartmentBudget;
import com.subguard.model.ExecutiveReportData;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.PaymentHistoryEntry;
import com.subguard.model.PriceHistoryEntry;
import com.subguard.model.Subscription;
import com.subguard.pattern.strategy.FixedExchangeRateProvider;
import com.subguard.repository.InMemoryFinancialRepository;
import com.subguard.service.AccountSecurityService;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.CurrencyConversionService;
import com.subguard.service.ServiceTemplateCatalog;
import com.subguard.service.UpdateCheckerService;
import com.subguard.ui.FxIcons;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Kurumsal refaktör ve P0-P3 özelliklerinin (Döviz Servisi, Fiyat Geçmişi,
 * Departman Bütçeleri, Ödeme Defteri, AES-256-GCM Şifreleme, Denetim İzi ve Offboarding)
 * kapsamlı birim testleri.
 */
class EnterpriseRefactoringTest {

    private InMemoryFinancialRepository repository;
    private FixedExchangeRateProvider rateProvider;
    private BudgetAnalysisService analysisService;

    @BeforeEach
    void setUp() {
        repository = new InMemoryFinancialRepository();
        rateProvider = new FixedExchangeRateProvider();
        analysisService = new BudgetAnalysisService(repository, rateProvider);
    }

    @Test
    @DisplayName("CurrencyConversionService geçerli kurlarda doğru dönüşüm yapmalı, tanımsız kurda istisna fırlatmalı")
    void testCurrencyConversionServiceStrictValidation() {
        CurrencyConversionService conversionService = new CurrencyConversionService(rateProvider, true);

        BigDecimal usdToTry = conversionService.convert(new BigDecimal("100.00"), Currency.USD, Currency.TRY);
        assertTrue(usdToTry.compareTo(new BigDecimal("1000.00")) > 0);

        assertThrows(CurrencyConversionException.class,
                () -> conversionService.convert(new BigDecimal("50.00"), null, Currency.TRY));
    }

    @Test
    @DisplayName("Abonelik fiyat artışı kaydedildiğinde PriceHistoryEntry otomatik oluşmalı")
    void testRecordPriceChangeTracksHistory() {
        Subscription sub = new AnnualSubscription(
                UUID.randomUUID().toString(),
                "JetBrains All Products",
                new BigDecimal("249.00"),
                Currency.USD,
                Category.SOFTWARE,
                LocalDate.now().minusMonths(6),
                LocalDate.now().minusMonths(6),
                true,
                "dev@sirket.com",
                new BigDecimal("15.0")
        );
        analysisService.addRecord(sub);

        repository.recordPriceChange(
                sub.getId(),
                sub.getTitle(),
                new BigDecimal("249.00"),
                new BigDecimal("289.00"),
                Currency.USD,
                LocalDate.now(),
                "2026 Yıllık Yenileme Zammı"
        );

        List<PriceHistoryEntry> history = analysisService.getPriceHistory(sub.getId());
        assertEquals(1, history.size());
        PriceHistoryEntry entry = history.get(0);
        assertEquals(0, new BigDecimal("249.00").compareTo(entry.getOldPrice()));
        assertEquals(0, new BigDecimal("289.00").compareTo(entry.getNewPrice()));
        assertTrue(entry.isPriceIncrease());
        assertTrue(entry.getChangePercent() > 15.0);
    }

    @Test
    @DisplayName("Departman bütçe limiti aşıldığında EXCEEDED durumu dönmeli")
    void testDepartmentBudgetThresholdStatus() {
        MonthlySubscription sub = new MonthlySubscription(
                UUID.randomUUID().toString(),
                "AWS Enterprise",
                new BigDecimal("50000.00"),
                Currency.TRY,
                Category.CLOUD,
                LocalDate.now().minusMonths(2),
                LocalDate.now().minusMonths(2),
                true,
                "ops@sirket.com"
        );
        sub.setDepartment("Mühendislik");
        analysisService.addRecord(sub);

        analysisService.saveDepartmentBudget("Mühendislik", new BigDecimal("40000.00"), Currency.TRY);

        List<BudgetAnalysisService.DepartmentBudgetSummary> summaries =
                analysisService.getDepartmentBudgetSummaries();
        BudgetAnalysisService.DepartmentBudgetSummary eng = summaries.stream()
                .filter(s -> s.department().equals("Mühendislik"))
                .findFirst()
                .orElseThrow();

        assertEquals(BudgetAnalysisService.DepartmentBudgetStatus.EXCEEDED, eng.status());
        assertTrue(eng.usagePercent().doubleValue() > 100.0);
    }

    @Test
    @DisplayName("Gerçekleşen ödeme defteri (PaymentHistoryEntry) ve çalışan offboarding doğru çalışmalı")
    void testPaymentLedgerAndEmployeeOffboarding() {
        MonthlySubscription sub = new MonthlySubscription(
                UUID.randomUUID().toString(),
                "Slack Pro",
                new BigDecimal("1200.00"),
                Currency.TRY,
                Category.SOFTWARE,
                LocalDate.now().minusMonths(3),
                LocalDate.now().minusMonths(3),
                true,
                "it@sirket.com"
        );
        sub.setLicenseTotalSeats(10);
        sub.setLicenseUsedSeats(3);
        sub.setAssignedMembers("ali@sirket.com, ayse@sirket.com, mehmet@sirket.com");
        analysisService.addRecord(sub);

        PaymentHistoryEntry payment = analysisService.recordSubscriptionPayment(sub, LocalDate.now(), "Tahsilat onaylandı");
        assertNotNull(payment);
        assertEquals(1, analysisService.getPaymentHistory().size());

        int removedCount = analysisService.offboardMemberFromAllSubscriptions("ayse@sirket.com");
        assertEquals(1, removedCount);

        Subscription updated = (Subscription) repository.findById(sub.getId()).orElseThrow();
        assertFalse(updated.hasAssignedMember("ayse@sirket.com"));
        assertEquals(2, updated.getLicenseUsedSeats());

        List<AuditLogEntry> logs = analysisService.getAuditLogs();
        assertFalse(logs.isEmpty());
    }

    @Test
    @DisplayName("AES-256-GCM şifreleme/çözme ve ExecutiveReportData üretimi hatasız çalışmalı")
    void testAesGcmEncryptionAndExecutiveReport() {
        String secretJson = "{\"organization\":\"SubLoom\",\"records\":12}";
        String encrypted = AccountSecurityService.encryptAesGcm(secretJson, "GucluParola!2026");
        assertNotNull(encrypted);
        assertNotEquals(secretJson, encrypted);

        String decrypted = AccountSecurityService.decryptAesGcm(encrypted, "GucluParola!2026");
        assertEquals(secretJson, decrypted);

        ExecutiveReportData reportData = analysisService.buildExecutiveReportData("SubLoom A.Ş.", LocalDate.now());
        assertNotNull(reportData);
        assertEquals("SubLoom A.Ş.", reportData.companyName());

        assertEquals(0, UpdateCheckerService.compareVersions("2.1.0", "2.1.0"));
        assertTrue(UpdateCheckerService.compareVersions("2.2.0", "2.1.0") > 0);
    }

    @Test
    @DisplayName("Tüm katalog servisleri, kurumsal SaaS markaları ve SubLoom için gerçek marka logosu (/logos/*.png) bulunmalı")
    void testBrandLogosExistForAllCatalogPresets() {
        assertNotNull(FxIcons.class.getResource("/logos/subloom.png"), "SubLoom uygulama logosu (/logos/subloom.png) mevcut olmalıdır");
        assertEquals("subloom", FxIcons.resolveBrandLogoKey("SubLoom"));

        for (var preset : ServiceTemplateCatalog.getAllPresets()) {
            String key = FxIcons.resolveBrandLogoKey(preset.getServiceName());
            assertNotNull(key, "Logo anahtarı çözümlenemedi: " + preset.getServiceName());
            assertNotNull(FxIcons.class.getResource("/logos/" + key + ".png"),
                    "Logo PNG dosyası eksik: /logos/" + key + ".png");
        }
        for (var preset : ServiceTemplateCatalog.getPresetsForAccountType(com.subguard.model.AccountType.COMPANY)) {
            String key = FxIcons.resolveBrandLogoKey(preset.getServiceName());
            assertNotNull(key, "Kurumsal logo anahtarı çözümlenemedi: " + preset.getServiceName());
            assertNotNull(FxIcons.class.getResource("/logos/" + key + ".png"),
                    "Kurumsal logo PNG dosyası eksik: /logos/" + key + ".png");
        }

        // Önceden başka markalara yanlış eşlenen veya eksik olan servislerin kendi özgün logolarına eşlendiğini doğrula
        assertEquals("yemeksepeti", FxIcons.resolveBrandLogoKey("Yemeksepeti Club"));
        assertEquals("trendyol", FxIcons.resolveBrandLogoKey("Trendyol Pass"));
        assertEquals("tod", FxIcons.resolveBrandLogoKey("TOD"));
        assertEquals("tod", FxIcons.resolveBrandLogoKey("beIN Connect"));
        assertEquals("exxen", FxIcons.resolveBrandLogoKey("Exxen"));
        assertEquals("midjourney", FxIcons.resolveBrandLogoKey("Midjourney"));
        assertEquals("perplexity", FxIcons.resolveBrandLogoKey("Perplexity Pro"));
        assertEquals("copilot", FxIcons.resolveBrandLogoKey("GitHub Copilot"));
        assertEquals("github", FxIcons.resolveBrandLogoKey("GitHub Enterprise"));
        assertEquals("google_one", FxIcons.resolveBrandLogoKey("Google One"));
        assertEquals("azure", FxIcons.resolveBrandLogoKey("Microsoft Azure"));
        assertEquals("onedrive", FxIcons.resolveBrandLogoKey("OneDrive"));
        assertEquals("apple_music", FxIcons.resolveBrandLogoKey("Apple Music"));
        assertEquals("apple_tv", FxIcons.resolveBrandLogoKey("Apple TV+"));

        List<String> extendedServices = List.of(
                "Yemeksepeti Club", "TOD", "Midjourney", "GitHub Copilot", "Google One",
                "Microsoft Azure", "OneDrive", "Apple Music", "Apple TV+",
                "GitLab", "Docker", "Postman", "Vercel", "Sentry", "Linear", "Jira",
                "Miro", "Framer", "Sketch", "Cloudflare", "DigitalOcean",
                "HubSpot", "Mailchimp", "Semrush", "Ahrefs", "Salesforce",
                "Asana", "Trello", "Monday", "Pluralsight", "GAİN", "TV+", "S Sport Plus", "Steam", "EA Play"
        );
        for (String svc : extendedServices) {
            String key = FxIcons.resolveBrandLogoKey(svc);
            assertNotNull(key, "Servis logo anahtarı çözümlenemedi: " + svc);
            assertNotNull(FxIcons.class.getResource("/logos/" + key + ".png"),
                    "Servis logo PNG dosyası eksik: /logos/" + key + ".png (" + svc + ")");
        }
    }

    @Test
    @DisplayName("Çoklu abonelik seçimi ile toplu düzenleme (Bulk Edit), duraklatma ve silme çalışmalı")
    void testBulkUpdateToggleAndRemoveRecords() {
        MonthlySubscription sub1 = new MonthlySubscription(
                "bulk-1", "Netflix", new BigDecimal("200.00"),
                Currency.TRY, LocalDate.now(), Category.STREAMING, "ali@mail.com"
        );
        MonthlySubscription sub2 = new MonthlySubscription(
                "bulk-2", "Spotify", new BigDecimal("100.00"),
                Currency.TRY, LocalDate.now(), Category.STREAMING, "ali@mail.com"
        );
        analysisService.addRecord(sub1);
        analysisService.addRecord(sub2);

        List<String> ids = List.of("bulk-1", "bulk-2");
        BudgetAnalysisService.BulkUpdateSpec spec = new BudgetAnalysisService.BulkUpdateSpec(
                Category.SOFTWARE,
                "Ar-Ge & Yapay Zeka",
                "Sanal Kart",
                "ortak@sirket.com",
                null,
                7,
                new BigDecimal("10"),
                null,
                null,
                "yeni@sirket.com",
                null
        );

        int updated = analysisService.bulkUpdateRecords(ids, spec);
        assertEquals(2, updated);

        Subscription u1 = (Subscription) repository.findById("bulk-1").orElseThrow();
        Subscription u2 = (Subscription) repository.findById("bulk-2").orElseThrow();
        assertEquals(Category.SOFTWARE, u1.getCategory());
        assertEquals("Ar-Ge & Yapay Zeka", u1.getDepartment());
        assertEquals("Sanal Kart", u1.getPaymentMethod());
        assertEquals("ortak@sirket.com", u1.getAssociatedEmail());
        assertEquals(7, u1.getReminderDaysBefore());
        assertEquals(0, new BigDecimal("220.00").compareTo(u1.getBaseAmount()));
        assertEquals(0, new BigDecimal("110.00").compareTo(u2.getBaseAmount()));
        assertTrue(u1.hasAssignedMember("yeni@sirket.com"));

        int toggled = analysisService.bulkToggleActiveRecords(ids);
        assertEquals(2, toggled);
        assertFalse(((Subscription) repository.findById("bulk-1").orElseThrow()).isActive());

        int removed = analysisService.bulkRemoveRecords(ids);
        assertEquals(2, removed);
        assertTrue(repository.findById("bulk-1").isEmpty());
        assertTrue(repository.findById("bulk-2").isEmpty());
    }
}
