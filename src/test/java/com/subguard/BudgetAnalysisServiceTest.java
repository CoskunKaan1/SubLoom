package com.subguard;

import com.subguard.exception.BudgetExceededException;
import com.subguard.exception.InvalidAmountException;
import com.subguard.model.*;
import com.subguard.model.Currency;
import com.subguard.pattern.factory.FinancialRecordFactory;
import com.subguard.pattern.strategy.FixedExchangeRateProvider;
import com.subguard.repository.InMemoryFinancialRepository;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.ReportExportService;
import com.subguard.service.ServiceTemplateCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Çekirdek OOP, Hazır Katalog, Kur Riski, Tasarruf Danışmanı ve Yedekten Geri Yükleme JUnit 5 Birim Testleri.
 */
class BudgetAnalysisServiceTest {

    private BudgetAnalysisService service;
    private FixedExchangeRateProvider rateProvider;

    @BeforeEach
    void setUp() {
        InMemoryFinancialRepository repo = new InMemoryFinancialRepository();
        rateProvider = new FixedExchangeRateProvider();
        rateProvider.updateRate(Currency.USD, new BigDecimal("35.00"));
        service = new BudgetAnalysisService(repo, rateProvider, new BigDecimal("1000.00"), Currency.TRY);
    }

    @Test
    @DisplayName("Çok biçimli (Polymorphic) aylık maliyet hesaplaması doğru çalışmalı")
    void shouldCalculatePolymorphicMonthlyCostCorrectly() {
        Subscription monthly = FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Spotify", new BigDecimal("100.00"),
                Currency.TRY, Category.STREAMING, LocalDate.now(), "ali@gmail.com"
        );

        Subscription annualUsd = FinancialRecordFactory.createSubscription(
                BillingCycle.ANNUAL, "GitHub Copilot", new BigDecimal("120.00"),
                Currency.USD, Category.SOFTWARE, LocalDate.now(), "ali@example.com"
        );

        service.addRecord(monthly);
        service.addRecord(annualUsd);

        assertEquals(new BigDecimal("450.00"), service.calculateTotalMonthlyCost());
    }

    @Test
    @DisplayName("Hazır Servis Şablonu Kataloğu (Prototype) abonelik nesnesini doğru üretmeli")
    void shouldCreateSubscriptionFromPresetCatalog() {
        List<ServicePreset> presets = ServiceTemplateCatalog.getAllPresets();
        assertFalse(presets.isEmpty());

        ServicePreset firstPreset = presets.get(0).clone();
        Subscription created = firstPreset.createSubscriptionInstance(LocalDate.now(), "kullanici@example.com");

        assertNotNull(created.getId());
        assertEquals(firstPreset.getDefaultAmount(), created.getBaseAmount());
        assertEquals("kullanici@example.com", created.getAssociatedEmail());
    }

    @Test
    @DisplayName("Negatif veya sıfır tutar girildiğinde InvalidAmountException fırlatılmalı")
    void shouldThrowInvalidAmountExceptionForNegativeAmount() {
        assertThrows(InvalidAmountException.class, () ->
                FinancialRecordFactory.createSubscription(
                        BillingCycle.MONTHLY, "Geçersiz", new BigDecimal("-10.00"),
                        Currency.TRY, Category.OTHER, LocalDate.now(), "test@gmail.com"
                )
        );
    }

    @Test
    @DisplayName("Aylık bütçe limiti aşıldığında BudgetExceededException fırlatılmalı")
    void shouldThrowBudgetExceededExceptionWhenLimitExceeded() {
        Subscription expensiveSub = FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Bulut Sunucu", new BigDecimal("40.00"),
                Currency.USD, Category.CLOUD, LocalDate.now(), "devops@gmail.com"
        );

        service.addRecord(expensiveSub);

        BudgetExceededException exception = assertThrows(
                BudgetExceededException.class,
                () -> service.verifyBudgetCompliance()
        );
        assertEquals(new BigDecimal("400.00"), exception.getExceededAmount());
    }

    @Test
    @DisplayName("Akıllı Tasarruf Danışmanı katalog yıllık fiyatına göre gerçek tasarrufu ve kategori çakışmasını doğru hesaplamalı")
    void shouldCalculateSavingsRecommendationsAndCategoryOverlaps() {
        MonthlySubscription s1 = (MonthlySubscription) FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Netflix", new BigDecimal("229.99"),
                Currency.TRY, Category.STREAMING, LocalDate.now(), "a@b.com");
        MonthlySubscription s2 = (MonthlySubscription) FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Disney+", new BigDecimal("164.90"),
                Currency.TRY, Category.STREAMING, LocalDate.now(), "a@b.com");

        service.addRecord(s1);
        service.addRecord(s2);

        List<BudgetAnalysisService.SavingsRecommendation> recs = service.getAnnualSwitchRecommendations();
        assertEquals(2, recs.size());
        assertNotEquals(new BigDecimal("17.00"), recs.get(0).suggestedDiscountPercent());

        assertEquals(1, service.getDuplicateCategoryWarnings().size());
        assertEquals(Category.STREAMING, service.getDuplicateCategoryWarnings().get(0).category());

        AnnualSubscription converted = service.convertMonthlyToAnnual(s2);
        assertEquals(s2.getId(), converted.getId());
        assertEquals(BillingCycle.ANNUAL, converted.getBillingCycle());
        assertEquals(new BigDecimal("1649.00"), converted.getBaseAmount());
    }

    @Test
    @DisplayName("CSV ve JSON yedek dışa/içe aktarma (Backup & Restore) kayıtları kayıpsız geri yüklemeli")
    void shouldExportAndImportBackupLosslessly(@TempDir Path tmp) {
        Subscription monthly = FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Spotify", new BigDecimal("59.99"),
                Currency.TRY, Category.STREAMING, LocalDate.of(2026, 10, 1), "test@gmail.com");
        AnnualSubscription annual = FinancialRecordFactory.createDiscountedAnnualSubscription(
                "JetBrains", new BigDecimal("149.00"),
                Currency.USD, Category.SOFTWARE, LocalDate.of(2026, 9, 15), "dev@uni.edu.tr", new BigDecimal("20"));

        List<FinancialRecord> originals = List.of(monthly, annual);
        ReportExportService exportService = new ReportExportService();

        Path csvPath = tmp.resolve("backup.csv");
        Path jsonPath = tmp.resolve("backup.json");

        exportService.exportToCsv(originals, rateProvider, csvPath);
        exportService.exportToJson(originals, rateProvider, jsonPath);

        List<FinancialRecord> fromCsv = exportService.importFromCsv(csvPath);
        List<FinancialRecord> fromJson = exportService.importFromJson(jsonPath);

        assertEquals(2, fromCsv.size());
        assertEquals(2, fromJson.size());
        assertEquals("Spotify", fromCsv.get(0).getTitle());
        assertEquals("JetBrains", fromJson.get(1).getTitle());
    }
}
