package com.subguard;

import com.subguard.core.usecase.TaxCalculationUseCase;
import com.subguard.core.usecase.TaxCalculationUseCase.TaxBreakdown;
import com.subguard.core.usecase.TaxCalculationUseCase.TaxSummary;
import com.subguard.model.*;
import com.subguard.pattern.strategy.FixedExchangeRateProvider;
import com.subguard.repository.sqlite.SqliteSubscriptionRepository;
import com.subguard.service.CalendarExportService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class Phase3CorporateAndCalendarTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Koltuk başına fiyatlandırma (pricePerSeat) etkinleştirildiğinde efektif taban tutar ve aylık yakım koltuk sayısıyla doğru orantılı hesaplanmalı")
    void shouldCalculateEffectiveBaseAmountWithSeatMultiplier() {
        MonthlySubscription sub = new MonthlySubscription(
                "GitHub Copilot Enterprise",
                new BigDecimal("19.00"),
                Currency.USD,
                Category.SOFTWARE,
                LocalDate.of(2026, 1, 1),
                "devops@sirket.com"
        );
        sub.setLicenseTotalSeats(10);
        sub.setLicenseUsedSeats(8);

        // Varsayılan: Koltuk başına fiyatlandırma kapalıyken taban tutar 19 USD'dir
        assertFalse(sub.isPricePerSeat());
        assertEquals(new BigDecimal("19.00"), sub.getEffectiveBaseAmount());

        // Koltuk başına fiyatlandırma açıldığında: 19 * 10 = 190.00 USD
        sub.setPricePerSeat(true);
        assertTrue(sub.isPricePerSeat());
        assertEquals(new BigDecimal("190.00"), sub.getEffectiveBaseAmount());

        FixedExchangeRateProvider provider = new FixedExchangeRateProvider();
        provider.updateRate(Currency.USD, new BigDecimal("34.00"));
        BigDecimal monthlyTRY = sub.calculateMonthlyCostInTRY(provider);
        // 190 USD * 34 = 6460.00 TL
        assertEquals(new BigDecimal("6460.00"), monthlyTRY);
    }

    @Test
    @DisplayName("TaxCalculationUseCase standart yurtiçi KDV, yurtdışı SaaS KDV-2 ve Stopaj kesintilerini kurumsal gerçekçilikle hesaplamalı")
    void shouldComputeAccurateCorporateTaxBreakdown() {
        TaxCalculationUseCase taxUseCase = new TaxCalculationUseCase();
        FixedExchangeRateProvider rateProvider = new FixedExchangeRateProvider();
        rateProvider.updateRate(Currency.USD, new BigDecimal("35.00"));

        // 1. Standart Yurtiçi Hizmet: 1.000 TL + %20 KDV
        MonthlySubscription domesticSub = new MonthlySubscription(
                "Yerli Muhasebe Bulutu",
                new BigDecimal("1000.00"),
                Currency.TRY,
                Category.SOFTWARE,
                LocalDate.of(2026, 1, 1),
                "muhasebe@sirket.com"
        );
        domesticSub.setVatRate(new BigDecimal("20"));
        TaxBreakdown domesticTax = taxUseCase.calculateRecordTaxes(domesticSub);
        assertEquals(new BigDecimal("1000.00"), domesticTax.netAmount());
        assertEquals(new BigDecimal("200.00"), domesticTax.vatAmount());
        assertEquals(BigDecimal.ZERO.setScale(2), domesticTax.reverseChargeVatAmount());
        assertEquals(new BigDecimal("1200.00"), domesticTax.vendorPayableAmount());
        assertEquals(new BigDecimal("1200.00"), domesticTax.totalCashOutflow());

        // 2. Yurt Dışı SaaS KDV-2 (Sorumlu Sıfatıyla KDV): 100 USD (3.500 TL) + %20 KDV-2
        MonthlySubscription saasSub = new MonthlySubscription(
                "AWS Cloud Hosting",
                new BigDecimal("100.00"),
                Currency.USD,
                Category.CLOUD,
                LocalDate.of(2026, 1, 1),
                "aws@sirket.com"
        );
        saasSub.setVatRate(new BigDecimal("20"));
        saasSub.setReverseChargeVat(true);

        TaxBreakdown saasTaxTRY = taxUseCase.calculateRecordTaxes(saasSub, rateProvider, Currency.TRY);
        assertEquals(new BigDecimal("3500.00"), saasTaxTRY.netAmount());
        assertEquals(new BigDecimal("700.00"), saasTaxTRY.vatAmount());
        assertTrue(saasTaxTRY.reverseChargeVat());
        assertEquals(new BigDecimal("700.00"), saasTaxTRY.reverseChargeVatAmount(), "KDV-2 vergi dairesine ödenecek tutardır");
        assertEquals(new BigDecimal("3500.00"), saasTaxTRY.vendorPayableAmount(), "Yurt dışı sağlayıcıya yalnızca net fatura tutarı ödenir");
        assertEquals(new BigDecimal("4200.00"), saasTaxTRY.totalCashOutflow(), "Toplam şirket nakit çıkışı 3.500 + 700 = 4.200 TL'dir");

        // 3. Stopajlı Danışmanlık: 10.000 TL + %20 Stopaj + %20 KDV
        OneTimeExpense consulting = new OneTimeExpense(
                "Siber Güvenlik Denetimi",
                new BigDecimal("10000.00"),
                Currency.TRY,
                Category.SOFTWARE,
                LocalDate.of(2026, 10, 25),
                "Güvenlik Danışmanı"
        );
        consulting.setVatRate(new BigDecimal("20"));
        consulting.setWithholdingRate(new BigDecimal("20"));

        TaxBreakdown consultTax = taxUseCase.calculateRecordTaxes(consulting);
        assertEquals(new BigDecimal("2000.00"), consultTax.vatAmount());
        assertEquals(new BigDecimal("2000.00"), consultTax.withholdingAmount());
        // Satıcıya ödenecek: Net (10.000) + KDV (2.000) - Stopaj (2.000) = 10.000 TL
        assertEquals(new BigDecimal("10000.00"), consultTax.vendorPayableAmount());
        assertEquals(new BigDecimal("12000.00"), consultTax.totalCashOutflow());

        // 4. Toplu Kümülatif Vergi Raporu
        TaxSummary summary = taxUseCase.calculateAggregateTaxes(
                List.of(domesticSub, saasSub, consulting),
                rateProvider,
                Currency.TRY
        );
        assertEquals(new BigDecimal("14500.00"), summary.totalNetAmount());
        assertEquals(new BigDecimal("700.00"), summary.totalReverseChargeVatAmount());
        assertEquals(new BigDecimal("2200.00"), summary.totalStandardVatAmount());
        assertEquals(new BigDecimal("2000.00"), summary.totalWithholdingAmount());
        assertEquals(new BigDecimal("17400.00"), summary.totalGrossCashOutflow());
    }

    @Test
    @DisplayName("CalendarExportService aktif abonelikler için RFC 5545 iCalendar (.ics) takvimi üretmeli")
    void shouldExportUniversalIcsCalendarWithRenewalsAndAlarms() throws Exception {
        MonthlySubscription sub = new MonthlySubscription(
                "Figma Enterprise",
                new BigDecimal("45.00"),
                Currency.USD,
                Category.SOFTWARE,
                LocalDate.of(2026, 1, 15),
                "design@sirket.com"
        );
        sub.setReminderDaysBefore(7);
        sub.setDepartment("Tasarım");
        sub.scheduleCancellationPlan(LocalDate.of(2026, 12, 31), 7, "Yıl sonunda alternatif araca geçilecek");

        String icsContent = CalendarExportService.generateIcsCalendar(List.of(sub), LocalDate.of(2026, 10, 25));
        assertNotNull(icsContent);
        assertTrue(icsContent.contains("BEGIN:VCALENDAR"));
        assertTrue(icsContent.contains("VERSION:2.0"));
        assertTrue(icsContent.contains("BEGIN:VEVENT"));
        assertTrue(icsContent.contains("SUMMARY:💳 [Yenileme] Figma Enterprise"));
        assertTrue(icsContent.contains("SUMMARY:⚠️ [İptal Planı] Figma Enterprise"));
        assertTrue(icsContent.contains("BEGIN:VALARM"));
        assertTrue(icsContent.contains("TRIGGER:-P7D"));
        assertTrue(icsContent.contains("END:VCALENDAR"));

        Path exportedFile = tempDir.resolve("subloom_calendar.ics");
        CalendarExportService.exportToFile(List.of(sub), exportedFile);
        assertTrue(Files.exists(exportedFile));
        assertTrue(Files.size(exportedFile) > 100);
    }

    @Test
    @DisplayName("SQLite V8 migrasyonu vergi ve koltuk çarpanı alanlarını (KDV, KDV-2, Stopaj, VKN) başarıyla kalıcı kılmalı")
    void shouldPersistV8TaxAndSeatMultiplierFieldsInSqliteAndFallbackTsv() throws Exception {
        Path dbFile = tempDir.resolve("v8_test.db");
        Path fallbackFile = tempDir.resolve("v8_fallback.tsv");
        SqliteSubscriptionRepository repo = new SqliteSubscriptionRepository("jdbc:sqlite:" + dbFile, fallbackFile, false);
        repo.setCurrentWorkspaceId("ws-v8-corp");

        MonthlySubscription sub = new MonthlySubscription(
                "OpenAI Team SaaS",
                new BigDecimal("30.00"),
                Currency.USD,
                Category.SOFTWARE,
                LocalDate.of(2026, 5, 10),
                "ai@sirket.com"
        );
        sub.setWorkspaceId("ws-v8-corp");
        sub.setLicenseTotalSeats(25);
        sub.setLicenseUsedSeats(20);
        sub.setPricePerSeat(true);
        sub.setVatRate(new BigDecimal("20"));
        sub.setReverseChargeVat(true);
        sub.setWithholdingRate(new BigDecimal("0"));
        sub.setVendorTaxId("US-OPENAI-9988");
        sub.setContractNoticeDays(30);
        sub.assignMemberToSeat("cto@sirket.com");

        repo.save(sub);

        // Yeni repository örneği ile DB'den oku
        SqliteSubscriptionRepository reader = new SqliteSubscriptionRepository("jdbc:sqlite:" + dbFile, fallbackFile, false);
        reader.setCurrentWorkspaceId("ws-v8-corp");
        var loadedOpt = reader.findById(sub.getId());
        assertTrue(loadedOpt.isPresent());

        FinancialRecord loaded = loadedOpt.get();
        assertEquals("OpenAI Team SaaS", loaded.getTitle());
        assertTrue(loaded.isPricePerSeat());
        assertEquals(new BigDecimal("20"), loaded.getVatRate());
        assertTrue(loaded.isReverseChargeVat());
        assertEquals(new BigDecimal("0"), loaded.getWithholdingRate());
        assertEquals("US-OPENAI-9988", loaded.getVendorTaxId());
        assertEquals(30, ((Subscription) loaded).getContractNoticeDays());
        assertTrue(((Subscription) loaded).hasAssignedMember("cto@sirket.com"));
        // 30 USD * 25 koltuk = 750 USD
        assertEquals(new BigDecimal("750.00"), loaded.getEffectiveBaseAmount());
    }

    @Test
    @DisplayName("Tüm 6 renk teması CSS kaynakları (/styles/*.css) classpath üzerinde mevcut olmalı")
    void shouldHaveAllSixThemeCssResourcesOnClasspath() {
        String[] requiredStylesheets = {
                "/styles/dark-theme.css",
                "/styles/dark-obsidian-theme.css",
                "/styles/dark-emerald-theme.css",
                "/styles/light-theme.css",
                "/styles/light-warm-theme.css",
                "/styles/light-nordic-theme.css"
        };

        for (String res : requiredStylesheets) {
            try (InputStream is = getClass().getResourceAsStream(res)) {
                assertNotNull(is, "CSS kaynağı classpath üzerinde bulunmalı: " + res);
            } catch (Exception e) {
                fail("CSS kaynağı okunamadı: " + res + " - " + e.getMessage());
            }
        }
    }
}
