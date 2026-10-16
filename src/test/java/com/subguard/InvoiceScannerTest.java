package com.subguard;

import com.subguard.model.BillingCycle;
import com.subguard.model.Currency;
import com.subguard.scanner.CsvBankStatementScanner;
import com.subguard.scanner.DetectedSubscription;
import com.subguard.scanner.InvoiceTextParser;
import com.subguard.scanner.LocalEmlFileScanner;
import com.subguard.scanner.PdfInvoiceScanner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Fatura ve Ekstre Avcısı (Regex ayrıştırıcı + çevrimdışı EML + CSV Banka Ekstresi + PDF Ekstre/Fatura) birim testleri.
 */
class InvoiceScannerTest {

    @Test
    @DisplayName("Türkçe binlik ve kuruş formatı (1.649,00 TL) doğru ayrıştırılmalı")
    void shouldParseTurkishAmountFormat() {
        Optional<DetectedSubscription> d = InvoiceTextParser.parse(
                "Disney+ <noreply@disney.com>", "Yıllık abonelik faturanız", "Toplam: 1.649,00 TL",
                LocalDate.now(), "test@gmail.com", "test");
        assertTrue(d.isPresent());
        assertEquals(new BigDecimal("1649.00"), d.get().amount());
        assertEquals(Currency.TRY, d.get().currency());
        assertEquals(BillingCycle.ANNUAL, d.get().cycle());
    }

    @Test
    @DisplayName("Türkçe büyük İ harfi içeren servis adları (İCLOUD, DİSNEY) doğru eşleşmeli")
    void shouldHandleTurkishUppercaseDottedI() {
        Optional<DetectedSubscription> d = InvoiceTextParser.parse(
                "APPLE <no_reply@email.apple.com>", "İCLOUD+ Aylık Ödeme Faturanız", "Tutar: 39,99 TL",
                LocalDate.now(), "test@gmail.com", "test");
        assertTrue(d.isPresent());
        assertEquals("Apple iCloud+", d.get().serviceName());
        assertEquals(BillingCycle.MONTHLY, d.get().cycle());
    }

    @Test
    @DisplayName("Alt bilgisinde yıllık kampanya reklamı geçen aylık faturalar AYLIK olarak kalmalı")
    void shouldNotMisclassifyMonthlyInvoiceWithAnnualPromoFooter() {
        String body = "Aylık abonelik tutarınız: 229,99 TL\nNot: Yıllık plana geçerek %20 tasarruf edebilirsiniz!";
        Optional<DetectedSubscription> d = InvoiceTextParser.parse(
                "Netflix <info@mailer.netflix.com>", "Netflix faturanız", body,
                LocalDate.now(), "test@gmail.com", "test");
        assertTrue(d.isPresent());
        assertEquals(BillingCycle.MONTHLY, d.get().cycle());
    }

    @Test
    @DisplayName("Fatura olmayan reklam/bülten e-postaları elenmeli")
    void shouldIgnoreNonInvoiceMail() {
        assertTrue(InvoiceTextParser.parse("Bülten <x@y.com>", "Büyük indirim!", "Hemen tıkla",
                LocalDate.now(), "a@b.com", "test").isEmpty());
    }

    @Test
    @DisplayName("Gömülü .eml faturaları (5 fatura + 1 reklam) doğru taranmalı")
    void shouldDetectBundledDemoInvoices(@TempDir Path tmp) throws Exception {
        Path folder = LocalEmlFileScanner.extractBundledDemoInvoices(tmp);
        List<DetectedSubscription> found = new LocalEmlFileScanner(folder).scanInvoices();

        assertEquals(5, found.size(), "Reklam e-postası elenmeli, 5 gerçek fatura yakalanmalı");
        assertTrue(found.stream().anyMatch(s -> s.serviceName().equals("Netflix") && s.currency() == Currency.TRY));
        assertTrue(found.stream().anyMatch(s -> s.serviceName().equals("ChatGPT Plus") && s.currency() == Currency.USD));
        DetectedSubscription jetbrains = found.stream()
                .filter(s -> s.serviceName().equals("JetBrains")).findFirst().orElseThrow();
        assertEquals(BillingCycle.ANNUAL, jetbrains.cycle());
        assertNotNull(jetbrains.toFinancialRecord().getId());
    }

    @Test
    @DisplayName("Gömülü CSV kredi kartı ekstresinden market/akaryakıt elenip 4 abonelik bulunmalı")
    void shouldDetectSubscriptionsFromBundledCsvStatement(@TempDir Path tmp) throws Exception {
        Path csvFile = CsvBankStatementScanner.extractBundledDemoCsv(tmp);
        List<DetectedSubscription> found = new CsvBankStatementScanner(csvFile).scanInvoices();

        assertEquals(4, found.size(), "Migros, Shell ve Starbucks elenmeli; 4 dijital abonelik bulunmalı");
        assertTrue(found.stream().anyMatch(s -> s.serviceName().equals("YouTube Premium")));
        assertTrue(found.stream().anyMatch(s -> s.serviceName().equals("GitHub Copilot") && s.currency() == Currency.USD));
        assertTrue(found.stream().anyMatch(s -> s.serviceName().equals("Xbox Game Pass")));
        assertTrue(found.stream().anyMatch(s -> s.serviceName().equals("Hepsiburada Premium")));
    }

    @Test
    @DisplayName("Virgülle ayrılmış ve tırnak içinde kuruş virgülü içeren CSV satırları doğru ayrıştırılmalı")
    void shouldParseCommaSeparatedCsvWithQuotedTurkishAmounts(@TempDir Path tmp) throws Exception {
        Path customCsv = tmp.resolve("virgullu_ekstre.csv");
        Files.writeString(customCsv,
                "Tarih,Açıklama,Tutar,Para Birimi,Hesap\n" +
                "15.10.2026,\"NETFLIX.COM AMSTERDAM\",\"229,99\",TRY,test@gmail.com\n",
                StandardCharsets.UTF_8);

        List<DetectedSubscription> found = new CsvBankStatementScanner(customCsv).scanInvoices();
        assertEquals(1, found.size());
        assertEquals("Netflix", found.get(0).serviceName());
        assertEquals(new BigDecimal("229.99"), found.get(0).amount());
    }

    @Test
    @DisplayName("PDF Banka Ekstresi / E-Fatura tarayıcısı market/akaryakıtı eleyip 4 aboneliği yakalamalı")
    void shouldDetectSubscriptionsFromBundledPdfStatement(@TempDir Path tmp) throws Exception {
        Path pdfFile = PdfInvoiceScanner.createBundledDemoPdf(tmp);
        List<DetectedSubscription> found = new PdfInvoiceScanner(pdfFile).scanInvoices();

        assertEquals(4, found.size(), "CarrefourSA ve Opet elenmeli; 4 abonelik yakalanmalı");
        assertTrue(found.stream().anyMatch(s -> s.serviceName().equals("Adobe Creative Cloud")));
        assertTrue(found.stream().anyMatch(s -> s.serviceName().equals("Discord Nitro") && s.currency() == Currency.USD));
        assertTrue(found.stream().anyMatch(s -> s.serviceName().equals("Amazon Prime")));
        assertTrue(found.stream().anyMatch(s -> s.serviceName().equals("Coursera") && s.cycle() == BillingCycle.ANNUAL));
    }
}
