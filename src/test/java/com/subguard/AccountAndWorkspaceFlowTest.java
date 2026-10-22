package com.subguard;

import com.subguard.model.*;
import com.subguard.model.Currency;
import com.subguard.pattern.factory.FinancialRecordFactory;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.pattern.strategy.FixedExchangeRateProvider;
import com.subguard.repository.AccountRepository;
import com.subguard.repository.SqliteFinancialRepository;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.service.LegalContractService;
import com.subguard.service.ServiceTemplateCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Düzenleme.md Madde 13 kapsamındaki tüm fonksiyonel, güvenlik, veri izolasyonu,
 * sözleşme onayı, tutorial, iptal planlama ve ayar test senaryolarını doğrulayan test sınıfı.
 */
class AccountAndWorkspaceFlowTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldRegisterPersonalAccountWhenMandatoryAgreementsAccepted() {
        Path dbFile = tempDir.resolve("personal_test.db");
        AccountRepository repo = new AccountRepository(dbFile);

        List<AgreementAcceptance> acceptances = List.of(
                new AgreementAcceptance(null, LegalContractService.TERMS_OF_USE, LegalContractService.CURRENT_VERSION, true),
                new AgreementAcceptance(null, LegalContractService.PRIVACY_POLICY, LegalContractService.CURRENT_VERSION, true),
                new AgreementAcceptance(null, LegalContractService.OPTIONAL_PRODUCT_UPDATES, LegalContractService.CURRENT_VERSION, false)
        );

        UserAccount created = repo.registerAccount(
                AccountType.PERSONAL,
                "Ahmet Yılmaz",
                "ahmet@example.com",
                "Sifre123!",
                "Ahmet — Kişisel Alan",
                "TRY",
                "Europe/Istanbul",
                acceptances
        );

        assertNotNull(created.getId());
        assertEquals(AccountType.PERSONAL, created.getAccountType());
        assertTrue(created.isPersonalAccount());
        assertFalse(created.isCompanyAccount());
        assertFalse(created.isTutorialCompleted(), "Yeni hesapta tutorial başlangıçta tamamlanmamış olmalıdır");
        assertNotEquals("Sifre123!", created.getPasswordHash(), "Parola düz metin olarak saklanmamalıdır");

        // Kimlik doğrulama testi
        assertTrue(repo.authenticate("ahmet@example.com", "Sifre123!").isPresent());
        assertFalse(repo.authenticate("ahmet@example.com", "YanlisSifre").isPresent());

        // Sözleşme versiyon ve zaman damgası kaydı testi
        List<AgreementAcceptance> storedAgreements = repo.findAcceptancesByAccount(created.getId());
        assertEquals(3, storedAgreements.size());
        assertTrue(storedAgreements.stream()
                .anyMatch(a -> LegalContractService.TERMS_OF_USE.equals(a.getContractCode())
                        && a.isAccepted()
                        && a.getAcceptedAt() != null
                        && !a.getAcceptedAt().isBlank()));
    }

    @Test
    void shouldRegisterCompanyAccountRequiringCompanyWorkspaceTerms() {
        Path dbFile = tempDir.resolve("company_test.db");
        AccountRepository repo = new AccountRepository(dbFile);

        // Şirket sözleşmesi eksikse hata fırlatmalı
        List<AgreementAcceptance> missingCompanyTerms = List.of(
                new AgreementAcceptance(null, LegalContractService.TERMS_OF_USE, LegalContractService.CURRENT_VERSION, true),
                new AgreementAcceptance(null, LegalContractService.PRIVACY_POLICY, LegalContractService.CURRENT_VERSION, true)
        );

        assertThrows(IllegalArgumentException.class, () -> repo.registerAccount(
                AccountType.COMPANY,
                "Ayşe Demir",
                "ayse@sirket.com",
                "Kurumsal123",
                "Demir Teknoloji A.Ş.",
                "USD",
                "Europe/Istanbul",
                missingCompanyTerms
        ));

        // Tüm zorunlu şirket sözleşmeleri onaylandığında başarılı olmalı (opsiyonel onay kutusu false olsa bile)
        List<AgreementAcceptance> completeCompanyTerms = List.of(
                new AgreementAcceptance(null, LegalContractService.TERMS_OF_USE, LegalContractService.CURRENT_VERSION, true),
                new AgreementAcceptance(null, LegalContractService.PRIVACY_POLICY, LegalContractService.CURRENT_VERSION, true),
                new AgreementAcceptance(null, LegalContractService.COMPANY_WORKSPACE_TERMS, LegalContractService.CURRENT_VERSION, true),
                new AgreementAcceptance(null, LegalContractService.OPTIONAL_PRODUCT_UPDATES, LegalContractService.CURRENT_VERSION, false)
        );

        UserAccount companyAcc = repo.registerAccount(
                AccountType.COMPANY,
                "Ayşe Demir",
                "ayse@sirket.com",
                "Kurumsal123",
                "Demir Teknoloji A.Ş.",
                "USD",
                "Europe/Istanbul",
                completeCompanyTerms
        );

        assertTrue(companyAcc.isCompanyAccount());
        assertEquals("Demir Teknoloji A.Ş.", companyAcc.getWorkspaceName());
        assertEquals(Currency.USD, companyAcc.getDefaultCurrency());
    }

    @Test
    void shouldRejectRegistrationWhenMandatoryAgreementsAreUnchecked() {
        Path dbFile = tempDir.resolve("reject_test.db");
        AccountRepository repo = new AccountRepository(dbFile);

        List<AgreementAcceptance> uncheckedTerms = List.of(
                new AgreementAcceptance(null, LegalContractService.TERMS_OF_USE, LegalContractService.CURRENT_VERSION, false),
                new AgreementAcceptance(null, LegalContractService.PRIVACY_POLICY, LegalContractService.CURRENT_VERSION, true)
        );

        assertThrows(IllegalArgumentException.class, () -> repo.registerAccount(
                AccountType.PERSONAL,
                "Test Kullanıcı",
                "test@example.com",
                "123456",
                "Test Alanı",
                "TRY",
                "Europe/Istanbul",
                uncheckedTerms
        ));
    }

    @Test
    void shouldIsolateSubscriptionsBetweenPersonalAndCompanyWorkspaces() {
        Path dbFile = tempDir.resolve("isolation_test.db");
        SqliteFinancialRepository finRepo = new SqliteFinancialRepository(dbFile);
        BudgetAnalysisService service = new BudgetAnalysisService(
                finRepo, new FixedExchangeRateProvider(), new BigDecimal("20000.00")
        );

        // 1. Kişisel çalışma alanında abonelik ekle
        finRepo.setCurrentWorkspaceId("ws-personal-1");
        Subscription netflix = FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Netflix", new BigDecimal("229.99"),
                Currency.TRY, Category.STREAMING, LocalDate.now(), "kisisel@mail.com"
        );
        service.addRecord(netflix);
        assertEquals(1, service.getAllRecords().size());

        // 2. Şirket çalışma alanına geç ve kurumsal lisanslı abonelik ekle
        finRepo.setCurrentWorkspaceId("ws-company-1");
        assertEquals(0, service.getAllRecords().size(), "Şirket çalışma alanı kişisel verileri görmemelidir");

        Subscription github = FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "GitHub Enterprise", new BigDecimal("210.00"),
                Currency.USD, Category.SOFTWARE, LocalDate.now(), "devops@sirket.com"
        );
        github.setDepartment("Mühendislik");
        github.setLicenseTotalSeats(25);
        github.setLicenseUsedSeats(20);
        service.addRecord(github);

        assertEquals(1, service.getAllRecords().size());
        assertEquals(25, service.getTotalLicenseSeats());
        assertEquals(20, service.getUsedLicenseSeats());

        Map<String, BigDecimal> deptBreakdown = service.getDepartmentBreakdownInTRY();
        assertTrue(deptBreakdown.containsKey("Mühendislik"));

        // 3. Tekrar kişisel çalışma alanına dönüldüğünde yalnızca kişisel abonelik görünmeli
        finRepo.setCurrentWorkspaceId("ws-personal-1");
        List<FinancialRecord> personalRecords = service.getAllRecords();
        assertEquals(1, personalRecords.size());
        assertEquals("Netflix", personalRecords.get(0).getTitle());
    }

    @Test
    void shouldPersistCancellationPlanAndReminderDetails() {
        Path dbFile = tempDir.resolve("cancel_plan_test.db");
        SqliteFinancialRepository finRepo = new SqliteFinancialRepository(dbFile);
        finRepo.setCurrentWorkspaceId("ws-cancel");
        BudgetAnalysisService service = new BudgetAnalysisService(
                finRepo, new FixedExchangeRateProvider(), new BigDecimal("5000.00")
        );

        Subscription adobe = FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Adobe Creative Cloud", new BigDecimal("59.99"),
                Currency.USD, Category.SOFTWARE, LocalDate.now().minusMonths(1).plusDays(10), "tasarim@sirket.com"
        );
        service.addRecord(adobe);

        LocalDate targetCancelDate = LocalDate.now().plusDays(8);
        adobe.scheduleCancellationPlan(targetCancelDate, 7, "Proje tamamlandı, lisans kapatılacak");
        service.updateRecord(adobe);

        List<Subscription> planned = service.getPlannedCancellations();
        assertEquals(1, planned.size());
        Subscription loaded = planned.get(0);
        assertTrue(loaded.isCancellationPlanned());
        assertEquals(targetCancelDate, loaded.getPlannedCancellationDate());
        assertEquals(7, loaded.getReminderDaysBefore());
        assertEquals("Proje tamamlandı, lisans kapatılacak", loaded.getCancellationReason());

        // Sağlayıcı resmi iptal URL doğrulaması
        String officialUrl = ServiceTemplateCatalog.getOfficialCancellationUrl("Adobe Creative Cloud");
        assertNotNull(officialUrl);
        assertTrue(officialUrl.startsWith("https://"));

        // İptal planını kaldırma testi
        loaded.clearCancellationPlan();
        service.updateRecord(loaded);
        assertTrue(service.getPlannedCancellations().isEmpty());
    }

    @Test
    void shouldPersistTutorialCompletionAndAllowRestartWithoutDataLoss() {
        Path dbFile = tempDir.resolve("tutorial_test.db");
        AccountRepository accRepo = new AccountRepository(dbFile);
        SqliteFinancialRepository finRepo = new SqliteFinancialRepository(dbFile);

        List<AgreementAcceptance> acceptances = List.of(
                new AgreementAcceptance(null, LegalContractService.TERMS_OF_USE, LegalContractService.CURRENT_VERSION, true),
                new AgreementAcceptance(null, LegalContractService.PRIVACY_POLICY, LegalContractService.CURRENT_VERSION, true)
        );
        UserAccount acc = accRepo.registerAccount(
                AccountType.PERSONAL, "Zeynep Kaya", "zeynep@example.com", "pass123",
                "Zeynep Kişisel", "TRY", "Europe/Istanbul", acceptances
        );
        finRepo.setCurrentWorkspaceId(acc.getId());
        finRepo.save(FinancialRecordFactory.createSubscription(
                BillingCycle.MONTHLY, "Spotify", new BigDecimal("59.99"),
                Currency.TRY, Category.STREAMING, LocalDate.now(), "zeynep@example.com"
        ));

        assertFalse(acc.isTutorialCompleted());
        acc.setTutorialCompleted(true);
        accRepo.updateAccount(acc);

        UserAccount reloaded = accRepo.findById(acc.getId()).orElseThrow();
        assertTrue(reloaded.isTutorialCompleted());
        assertEquals(1, finRepo.findAll().size(), "Tutorial durumu değiştiğinde mevcut abonelikler korunmalıdır");
    }

    @Test
    void shouldPersistThemeAndLanguagePreferencesIndependentlyOfCurrency() {
        AppConfigManager config = AppConfigManager.getInstance();
        String originalLang = config.getLanguageCode();
        String originalTheme = config.getThemeMode();

        try {
            for (String code : List.of("tr", "en", "de", "fr", "es", "ru")) {
                config.setLanguageCode(code);
                assertEquals(code, config.getLanguageCode());
                assertNotNull(Category.STREAMING.getDisplayName());
                assertFalse(Category.STREAMING.getDisplayName().isBlank());
                assertNotNull(BillingCycle.MONTHLY.toString());
                assertNotNull(Currency.USD.getDescription());
                assertNotNull(com.subguard.util.I18n.trEn("Abonelik Ekle", "Add Subscription"));
                assertNotNull(LegalContractService.getTermsOfUse().title());
                assertFalse(LegalContractService.getTermsOfUse().title().isBlank());
            }

            config.setLanguageCode("de");
            assertEquals("Neues Abo hinzufügen", com.subguard.util.I18n.trEn("Yeni Abonelik Ekle", "Add Subscription"));
            assertEquals("Nutzungsbedingungen und Softwarelizenzvertrag", LegalContractService.getTermsOfUse().title());
            assertEquals("Plan speichern", com.subguard.util.I18n.trEn("Planı Kaydet", "Save Plan"));

            config.setLanguageCode("ru");
            assertEquals("Добавить подписку", com.subguard.util.I18n.trEn("Abonelik Ekle", "Add Subscription"));
            assertEquals("Условия использования и лицензионное соглашение", LegalContractService.getTermsOfUse().title());

            config.setThemeMode("LIGHT");
            assertEquals("LIGHT", config.getThemeMode());
            assertFalse(config.isDarkThemePreferred());

            config.setThemeMode("DARK");
            assertEquals("DARK", config.getThemeMode());
            assertTrue(config.isDarkThemePreferred());
        } finally {
            config.setLanguageCode(originalLang);
            config.setThemeMode(originalTheme);
        }
    }
}
