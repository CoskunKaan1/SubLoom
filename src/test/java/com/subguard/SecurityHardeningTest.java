package com.subguard;

import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.UserAccount;
import com.subguard.repository.AccountRepository;
import com.subguard.repository.sqlite.SqliteSubscriptionRepository;
import com.subguard.service.AccountSecurityService;
import com.subguard.service.UpdateCheckerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Faz 5 – Faz 8: Güvenlik Sertleştirmesi, Standart Parola Politikası (8+ karakter; büyük/küçük harf,
 * sayı ve özel karakter), Arka Plan PBKDF2 + AES-256-GCM Şifreleme ve Windows v2.5.0 Doğrulama Testleri.
 */
class SecurityHardeningTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Parola politikası en az 8 karakter, büyük harf, küçük harf, sayı ve özel karakter zorunluluğunu denetlemeli")
    void shouldEnforceStandardPasswordComplexityPolicy() {
        // Geçersiz parolalar (kısa, büyük harf yok, küçük harf yok, rakam yok, özel karakter yok)
        assertFalse(AccountSecurityService.isPasswordCompliant(null));
        assertFalse(AccountSecurityService.isPasswordCompliant("1234"));
        assertFalse(AccountSecurityService.isPasswordCompliant("Ab1!abc")); // 7 karakter (< 8)
        assertFalse(AccountSecurityService.isPasswordCompliant("kucukharf123!")); // büyük harf yok
        assertFalse(AccountSecurityService.isPasswordCompliant("BUYUKHARF123!")); // küçük harf yok
        assertFalse(AccountSecurityService.isPasswordCompliant("RakamYokSifre!")); // rakam yok
        assertFalse(AccountSecurityService.isPasswordCompliant("OzelKarakterYok123")); // özel karakter yok

        String salt = AccountSecurityService.generateSalt();
        assertThrows(IllegalArgumentException.class, () -> AccountSecurityService.hashPassword("1234", salt));
        assertThrows(IllegalArgumentException.class, () -> AccountSecurityService.hashPassword("OzelYok123", salt));
        assertThrows(IllegalArgumentException.class, () -> AccountSecurityService.encryptAesGcm("veri", "zayif123"));

        // Geçerli güçlü parola
        assertTrue(AccountSecurityService.isPasswordCompliant("SubLoom#2026"));
        String hash = AccountSecurityService.hashPassword("SubLoom#2026", salt);
        assertNotNull(hash);
        assertTrue(AccountSecurityService.verifyPassword("SubLoom#2026", hash, salt));
        assertFalse(AccountSecurityService.verifyPassword("Yanlis#2026", hash, salt));
        assertFalse(AccountSecurityService.verifyPassword("1234", hash, salt));
    }

    @Test
    @DisplayName("Otomatik üretilen arka plan parolaları her zaman standart politikaya uygun olmalı ve arka plan şifrelemesi çalışmalı")
    void shouldGenerateCompliantPasswordsAndEncryptInBackground() {
        for (int i = 0; i < 20; i++) {
            String generated = AccountSecurityService.generateCompliantPassword();
            assertTrue(generated.length() >= 16);
            assertTrue(AccountSecurityService.isPasswordCompliant(generated),
                    "Üretilen parola standart politikaya uymalı: " + generated);
        }

        String secretData = "Netflix\t229.99\tkullanici@sirket.com";
        String bgEncrypted = AccountSecurityService.encryptInBackground(secretData);
        assertTrue(bgEncrypted.startsWith("SUBLOOM_ENC_V1:"));
        assertFalse(bgEncrypted.contains("Netflix"));
        assertFalse(bgEncrypted.contains("kullanici@sirket.com"));
        assertEquals(secretData, AccountSecurityService.decryptInBackground(bgEncrypted));
    }

    @Test
    @DisplayName("Fallback TSV dosyası diskte düz metin yerine arka planda AES-256-GCM ile şifrelenmiş olarak saklanmalı")
    void shouldEncryptFallbackTsvFileInBackgroundOnDisk() throws Exception {
        Path dbFile = tempDir.resolve("fallback_test.db");
        Path fallbackTsv = tempDir.resolve("subguard_records_backup.tsv");

        SqliteSubscriptionRepository subRepo = new SqliteSubscriptionRepository("jdbc:sqlite:" + dbFile, fallbackTsv, false);
        subRepo.setCurrentWorkspaceId("ws-secure");

        MonthlySubscription sub = new MonthlySubscription(
                "Gizli Kurumsal SaaS", new BigDecimal("499.00"), Currency.USD,
                Category.SOFTWARE, LocalDate.of(2026, 10, 24), "ceo@gizlisirket.com"
        );
        sub.setWorkspaceId("ws-secure");
        subRepo.save(sub);

        assertTrue(Files.exists(fallbackTsv), "Fallback dosyası oluşturulmalı");
        String rawDiskContent = Files.readString(fallbackTsv, StandardCharsets.UTF_8);
        assertTrue(rawDiskContent.startsWith("SUBLOOM_ENC_V1:"), "Fallback dosyası AES-256-GCM başlığı taşımalı");
        assertFalse(rawDiskContent.contains("Gizli Kurumsal SaaS"), "Düz metin abonelik adı diskte bulunmamalı");
        assertFalse(rawDiskContent.contains("ceo@gizlisirket.com"), "Düz metin e-posta diskte bulunmamalı");

        // İkinci bir örnek şifreli dosyayı arka planda çözüp okuyabilmeli
        SqliteSubscriptionRepository readerRepo = new SqliteSubscriptionRepository("jdbc:sqlite:" + dbFile, fallbackTsv, false);
        readerRepo.setCurrentWorkspaceId("ws-secure");
        assertEquals(1, readerRepo.count());
        assertEquals("Gizli Kurumsal SaaS", readerRepo.findAll().get(0).getTitle());
    }

    @Test
    @DisplayName("Tek tıkla hızlı kişisel başlangıç hesabı arka planda güçlü şifreyle oluşturulmalı ve sabit '1234'/'subguard' kabul etmemeli")
    void shouldCreateQuickStartPersonalAccountWithBackgroundEncryption() {
        AccountRepository repo = new AccountRepository(tempDir.resolve("quickstart.db"));
        UserAccount quickAcc = repo.createOrGetQuickStartPersonalAccount();

        assertNotNull(quickAcc);
        assertTrue(quickAcc.isPersonalAccount());
        assertFalse(repo.authenticate(quickAcc.getEmail(), "1234").isPresent());
        assertFalse(repo.authenticate(quickAcc.getEmail(), "subguard").isPresent());
        assertEquals("2.5.0", UpdateCheckerService.CURRENT_VERSION);
    }
}
