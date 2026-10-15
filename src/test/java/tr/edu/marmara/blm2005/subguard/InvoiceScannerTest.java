package tr.edu.marmara.blm2005.subguard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.marmara.blm2005.subguard.model.BillingCycle;
import tr.edu.marmara.blm2005.subguard.model.Currency;
import tr.edu.marmara.blm2005.subguard.scanner.DetectedSubscription;
import tr.edu.marmara.blm2005.subguard.scanner.InvoiceTextParser;
import tr.edu.marmara.blm2005.subguard.scanner.LocalEmlFileScanner;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Adım 5: Fatura Avcısı (Regex ayrıştırıcı + çevrimdışı EML tarayıcı) birim testleri.
 */
class InvoiceScannerTest {

    @Test
    void shouldParseTurkishAmountFormat() {
        Optional<DetectedSubscription> d = InvoiceTextParser.parse(
                "Disney+ <noreply@disney.com>", "Yıllık abonelik faturanız", "Toplam: 1.649,00 TL",
                LocalDate.now(), "a@b.com", "test");
        assertTrue(d.isPresent());
        assertEquals(0, new BigDecimal("1649.00").compareTo(d.get().amount()));
        assertEquals(Currency.TRY, d.get().currency());
        assertEquals(BillingCycle.ANNUAL, d.get().cycle());
    }

    @Test
    void shouldIgnoreNonInvoiceMail() {
        assertTrue(InvoiceTextParser.parse("Bülten <x@y.com>", "Büyük indirim!", "Hemen tıkla",
                LocalDate.now(), "a@b.com", "test").isEmpty());
    }

    @Test
    void shouldDetectBundledDemoInvoices(@TempDir Path tmp) throws Exception {
        Path folder = LocalEmlFileScanner.extractBundledDemoInvoices(tmp);
        List<DetectedSubscription> found = new LocalEmlFileScanner(folder).scanInvoices();

        assertEquals(5, found.size(), "Reklam e-postası hariç 5 fatura bulunmalı");
        DetectedSubscription jetbrains = found.stream()
                .filter(s -> s.serviceName().equals("JetBrains")).findFirst().orElseThrow();
        assertEquals(Currency.EUR, jetbrains.currency());
        assertEquals(BillingCycle.ANNUAL, jetbrains.cycle());
        assertNotNull(jetbrains.toFinancialRecord().getId());
    }
}
