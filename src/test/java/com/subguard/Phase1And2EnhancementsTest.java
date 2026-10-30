package com.subguard;

import com.subguard.model.Currency;
import com.subguard.pattern.strategy.ExchangeRateProvider;
import com.subguard.pattern.strategy.FixedExchangeRateProvider;
import com.subguard.pattern.strategy.TcmbLiveExchangeRateProvider;
import com.subguard.scanner.DetectedSubscription;
import com.subguard.scanner.InvoiceTextParser;
import com.subguard.service.CurrencyConversionService;
import com.subguard.service.LocalKeyVault;
import com.subguard.service.WorkspaceCredentialStore;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class Phase1And2EnhancementsTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("InvoiceTextParser tek basamaklı ondalık fatura tutarlarını (19.5 TL, $9.9) 10 ile çarpmadan doğru ayrıştırmalı")
    void shouldParseSingleDecimalAmountsAccuratelyWithoutShifting() {
        Optional<DetectedSubscription> res1 = InvoiceTextParser.parse(
                "fatura@digitalocean.com",
                "Aylık Sunucu Faturanız: 19.5 TL",
                "Toplam ödenecek tutar: 19.5 TL",
                LocalDate.of(2026, 10, 25),
                "user@example.com",
                "TestSource"
        );
        assertTrue(res1.isPresent(), "19.5 TL faturası başarıyla tespit edilmeli");
        assertEquals(new BigDecimal("19.50"), res1.get().amount());
        assertEquals(Currency.TRY, res1.get().currency());

        Optional<DetectedSubscription> res2 = InvoiceTextParser.parse(
                "billing@github.com",
                "GitHub Copilot Receipt: $9.9",
                "Your subscription total is $9.9 per month",
                LocalDate.of(2026, 10, 25),
                "dev@example.com",
                "TestSource"
        );
        assertTrue(res2.isPresent(), "$9.9 faturası başarıyla tespit edilmeli");
        assertEquals(new BigDecimal("9.90"), res2.get().amount());
        assertEquals(Currency.USD, res2.get().currency());

        Optional<DetectedSubscription> res3 = InvoiceTextParser.parse(
                "billing@spotify.com",
                "Spotify Premium Faturası: 299.00 TL",
                "Aylık ücret: 299.00 TL",
                LocalDate.of(2026, 10, 25),
                "listener@example.com",
                "TestSource"
        );
        assertTrue(res3.isPresent());
        assertEquals(new BigDecimal("299.00"), res3.get().amount());
    }

    @Test
    @DisplayName("CurrencyConversionService ağ veya kur sağlayıcı çöktüğünde 1:1 hatalı nominal dönmek yerine güvenli kur tablosunu ve uyarı kaydını kullanmalı")
    void shouldFallbackToSafeRatesInsteadOfOneToOneWhenProviderFails() {
        ExchangeRateProvider failingProvider = new ExchangeRateProvider() {
            @Override
            public BigDecimal getRateToTRY(Currency currency) {
                throw new IllegalStateException("Simüle edilmiş kur sunucusu kesintisi");
            }
            @Override
            public BigDecimal convertToTRY(BigDecimal amount, Currency fromCurrency) {
                throw new IllegalStateException("Simüle edilmiş kur sunucusu kesintisi");
            }
            @Override
            public BigDecimal convert(BigDecimal amount, Currency from, Currency to) {
                throw new IllegalStateException("Simüle edilmiş kur sunucusu kesintisi");
            }
            @Override
            public String getProviderName() {
                return "FailingTestProvider";
            }
        };

        CurrencyConversionService service = new CurrencyConversionService(failingProvider);
        BigDecimal converted = service.convertSafe(new BigDecimal("100.00"), Currency.USD, Currency.TRY);

        assertNotNull(converted);
        assertNotEquals(new BigDecimal("100.00"), converted, "Kur hatasında 100 USD nominal 100 TL'ye eşit olamaz");
        assertTrue(converted.compareTo(new BigDecimal("3000.00")) >= 0, "USD -> TRY güvenli taban kur ile çevrilmeli");

        var warnings = service.getConversionWarnings();
        assertFalse(warnings.isEmpty(), "Kur fallback durumunda uyarı listesine kayıt düşülmeli");
        assertTrue(warnings.get(0).contains("USD") && warnings.get(0).contains("TRY"));
    }

    @Test
    @DisplayName("TcmbLiveExchangeRateProvider XML bülten tarihini (Tarih_Date Tarih/Date) ayrıştırmalı")
    void shouldParseTcmbBulletinDateFromXml() throws Exception {
        TcmbLiveExchangeRateProvider provider = new TcmbLiveExchangeRateProvider();
        String sampleTcmbXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <?xml-stylesheet type="text/xsl" href="isokur.xsl"?>
                <Tarih_Date Tarih="24.10.2026" Date="10/24/2026" Bulten_No="2026/205">
                    <Currency CrossOrder="0" Kod="USD" CurrencyCode="USD">
                        <Unit>1</Unit>
                        <Isim>ABD DOLARI</Isim>
                        <CurrencyName>US DOLLAR</CurrencyName>
                        <ForexBuying>34.2500</ForexBuying>
                        <ForexSelling>34.3100</ForexSelling>
                        <BanknoteBuying>34.2260</BanknoteBuying>
                        <BanknoteSelling>34.3614</BanknoteSelling>
                    </Currency>
                    <Currency CrossOrder="1" Kod="EUR" CurrencyCode="EUR">
                        <Unit>1</Unit>
                        <Isim>EURO</Isim>
                        <CurrencyName>EURO</CurrencyName>
                        <ForexBuying>37.1000</ForexBuying>
                        <ForexSelling>37.1800</ForexSelling>
                    </Currency>
                </Tarih_Date>
                """;

        provider.parseTcmbXml(sampleTcmbXml);
        assertEquals(new BigDecimal("34.31"), provider.getRateToTRY(Currency.USD));
        assertEquals(new BigDecimal("37.18"), provider.getRateToTRY(Currency.EUR));
        assertEquals("24.10.2026", provider.getBulletinDate());
        assertTrue(provider.getLastUpdatedTime().contains("24.10.2026"));
    }

    @Test
    @DisplayName("LocalKeyVault DPAPI ve makine anahtarı zarfı ile rastgele 256-bit anahtarı güvenle kalıcı kılmalı")
    void shouldPersistMasterKeySecurelyWithLocalKeyVault() {
        String masterKey = LocalKeyVault.getOrCreateMasterPassphrase();
        assertNotNull(masterKey);
        assertTrue(masterKey.length() >= 32);

        // İkinci çağrıda aynı anahtar geri yüklenmeli
        String reloadedKey = LocalKeyVault.getOrCreateMasterPassphrase();
        assertEquals(masterKey, reloadedKey);
    }

    @Test
    @DisplayName("WorkspaceCredentialStore OAuth belirteç dosyasını (StoredCredential) diskte şifreli saklamalı")
    void shouldEncryptStoredCredentialAtRest() throws Exception {
        Path tokenDir = tempDir.resolve("tokens");
        Files.createDirectories(tokenDir);
        Path credFile = tokenDir.resolve("StoredCredential");
        String secretTokenPayload = "{\"access_token\":\"ya29.secret\",\"refresh_token\":\"1//04ref\"}";
        Files.writeString(credFile, secretTokenPayload);

        WorkspaceCredentialStore.encryptStoredCredentialAtRest(tokenDir);
        String encryptedOnDisk = Files.readString(credFile);
        assertTrue(encryptedOnDisk.startsWith("SUBLOOM_CRED_ENC_V1:"));
        assertFalse(encryptedOnDisk.contains("ya29.secret"));

        WorkspaceCredentialStore.decryptStoredCredentialForSession(tokenDir);
        String decryptedForSession = Files.readString(credFile);
        assertEquals(secretTokenPayload, decryptedForSession);
    }
}
