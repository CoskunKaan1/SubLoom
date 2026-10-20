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
 * Fatura ve Ekstre Tara (Regex ayrıştırıcı + çevrimdışı EML + CSV Banka Ekstresi + PDF Ekstre/Fatura) birim testleri.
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

    @Test
    @DisplayName("Google Play / Google AI Pro HTML sipariş e-postaları (0,00 TL vergi/indirim satırı ve &nbsp; / &#8378; içerse bile) doğru ayrıştırılmalı")
    void shouldParseGoogleProPlayReceiptWithHtmlEntitiesAndZeroTaxLine() {
        String htmlBody = """
                <html><head><style>.price { font-size: 14.00px; }</style></head>
                <body>
                <div>Google Play'den yaptığınız satın alma işlemi</div>
                <table>
                  <tr><td>Ürün</td><td>Google One (Google AI Pro 2 TB)</td></tr>
                  <tr><td>İndirim / Vergi</td><td>&#8378;&nbsp;0,00</td></tr>
                  <tr><td>Toplam</td><td>&#8378;\u00A0719,99/ay</td></tr>
                </table>
                </body></html>
                """;
        String cleanedBody = InvoiceTextParser.cleanHtmlToText(htmlBody);
        Optional<DetectedSubscription> detected = InvoiceTextParser.parse(
                "Google Play <googleplay-noreply@google.com>",
                "Google Play siparişiniz (28 Eyl 2026)",
                cleanedBody,
                LocalDate.of(2026, 9, 28),
                "kullanici@gmail.com",
                "Gmail: msg-google-pro"
        );

        assertTrue(detected.isPresent(), "Google AI Pro sipariş e-postası yakalanmalı");
        assertEquals("Google AI Pro", detected.get().serviceName());
        assertEquals(new BigDecimal("719.99"), detected.get().amount());
        assertEquals(Currency.TRY, detected.get().currency());
        assertEquals(BillingCycle.MONTHLY, detected.get().cycle());
    }

    @Test
    @DisplayName("Şirket planı (COMPANY) şablonlarında hiçbir öğrenci planı yer almamalı")
    void companyPresetsShouldNeverContainStudentPlans() {
        var companyPresets = com.subguard.service.ServiceTemplateCatalog.getPresetsForAccountType(
                com.subguard.model.AccountType.COMPANY
        );
        assertFalse(companyPresets.isEmpty());
        assertTrue(companyPresets.stream().noneMatch(p ->
                p.getFullTitle().toLowerCase().contains("öğrenci")
                        || p.getFullTitle().toLowerCase().contains("ogrenci")
                        || p.getFullTitle().toLowerCase().contains("student")
        ), "Şirket planında öğrenci şablonu bulunmamalı");
    }

    @Test
    @DisplayName("Uber, BKM Express, kargo/alışveriş fişleri ve indirim/kampanya reklamları kesin olarak elenmeli")
    void shouldFilterOutAdsPromosAndNonSubscriptionReceipts() {
        // 1. Uber yolculuk makbuzu elenmeli
        assertTrue(InvoiceTextParser.parse(
                "Uber Receipts <noreply@uber.com>",
                "Uber yolculuk makbuzunuz",
                "Toplam ödeme: 30,00 TL",
                LocalDate.now(), "test@gmail.com", "Gmail: 1"
        ).isEmpty(), "Uber makbuzu abonelik değildir, elenmeli");

        // 2. BKM Express tek seferlik ödeme bildirimi elenmeli
        assertTrue(InvoiceTextParser.parse(
                "BKM Express <bilgi@bkmexpress.com.tr>",
                "BKM Express ödeme makbuzunuz",
                "İşlem tutarı: 275,00 TL",
                LocalDate.now(), "test@gmail.com", "Gmail: 2"
        ).isEmpty(), "BKM Express işlemi abonelik değildir, elenmeli");

        // 3. Bilinen bir servisten gelse bile indirim/reklam/kampanya e-postası elenmeli
        assertTrue(InvoiceTextParser.parse(
                "Netflix <info@mailer.netflix.com>",
                "Netflix'te %50 indirim fırsatı! Hemen geri dönün",
                "Aylık abonelik şimdi sadece 119,99 TL!",
                LocalDate.now(), "test@gmail.com", "Gmail: 3"
        ).isEmpty(), "Reklam ve kampanya mailleri elenmeli");

        // 4. Alt bilgisinde YouTube / Google Play linki olan normal alışveriş faturası elenmeli
        assertTrue(InvoiceTextParser.parse(
                "X Mağazası <fatura@xmagaza.com>",
                "Alışveriş faturanız hazır",
                "Sipariş tutarı: 450,00 TL. Bizi YouTube'da takip edin: https://youtube.com/xmagaza Google Play'den indirin",
                LocalDate.now(), "test@gmail.com", "Gmail: 4"
        ).isEmpty(), "Altbilgideki sosyal medya linkleri yüzünden sahte abonelik üretilmemeli");
    }
}
