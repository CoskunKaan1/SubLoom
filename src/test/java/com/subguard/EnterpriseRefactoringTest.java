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
import com.subguard.service.UpdateCheckerService;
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
}
