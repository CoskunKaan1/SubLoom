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
import java.util.Optional;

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
                "Kurumsal123!",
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
                "Kurumsal123!",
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
                "TestSifre123!",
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
                AccountType.PERSONAL, "Zeynep Kaya", "zeynep@example.com", "Zeynep123!",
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

            config.setLanguageCode("en");
            assertEquals("Scan Invoices & Statements", com.subguard.util.I18n.t("btn.scan.invoices", "Fatura & Ekstre Tara"));
            assertEquals("My Subscriptions", com.subguard.util.I18n.t("nav.personal.subs", "Aboneliklerim"));
            assertEquals("All Categories", com.subguard.util.I18n.t("filter.all.categories", "Tüm Kategoriler"));
            assertEquals(" / mo", com.subguard.util.I18n.trEn(" / ay", " / mo"));

            config.setLanguageCode("de");
            assertEquals("Neues Abo hinzufügen", com.subguard.util.I18n.trEn("Yeni Abonelik Ekle", "Add Subscription"));
            assertEquals("Nutzungsbedingungen und Softwarelizenzvertrag", LegalContractService.getTermsOfUse().title());
            assertEquals("Plan speichern", com.subguard.util.I18n.trEn("Planı Kaydet", "Save Plan"));
            assertEquals("Rechnungen & Auszüge scannen", com.subguard.util.I18n.t("btn.scan.invoices", "Fatura & Ekstre Tara"));
            assertEquals(" / Monat", com.subguard.util.I18n.trEn(" / ay", " / mo"));
            assertEquals("Ingenieurwesen", com.subguard.util.I18n.translateDepartment("Mühendislik"));
            assertEquals("Massenbearbeitung (3)", com.subguard.util.I18n.trEn("Toplu Düzenle (3)", "Bulk Edit (3)"));

            config.setLanguageCode("fr");
            assertEquals("Scanner factures & relevés", com.subguard.util.I18n.t("btn.scan.invoices", "Fatura & Ekstre Tara"));
            assertEquals("Mes Abonnements", com.subguard.util.I18n.t("nav.personal.subs", "Aboneliklerim"));
            assertEquals("Ingénierie", com.subguard.util.I18n.translateDepartment("Mühendislik"));

            config.setLanguageCode("es");
            assertEquals("Escanear facturas y extractos", com.subguard.util.I18n.t("btn.scan.invoices", "Fatura & Ekstre Tara"));
            assertEquals("Mis Suscripciones", com.subguard.util.I18n.t("nav.personal.subs", "Aboneliklerim"));
            assertEquals("Ingeniería", com.subguard.util.I18n.translateDepartment("Mühendislik"));

            config.setLanguageCode("ru");
            assertEquals("Добавить подписку", com.subguard.util.I18n.trEn("Abonelik Ekle", "Add Subscription"));
            assertEquals("Условия использования и лицензионное соглашение", LegalContractService.getTermsOfUse().title());
            assertEquals("Сканировать счета и выписки", com.subguard.util.I18n.t("btn.scan.invoices", "Fatura & Ekstre Tara"));
            assertEquals("Инженерия", com.subguard.util.I18n.translateDepartment("Mühendislik"));

            for (String lightTheme : List.of("LIGHT", "LIGHT_WARM", "LIGHT_NORDIC")) {
                config.setThemeMode(lightTheme);
                assertEquals(lightTheme, config.getThemeMode());
                assertFalse(config.isDarkThemePreferred());
                com.subguard.ui.ThemePalette.setupTheme(lightTheme);
                assertFalse(com.subguard.ui.ThemePalette.isDark());
                assertEquals(lightTheme, com.subguard.ui.ThemePalette.getActivePreset().getId());
                String cssUrl = com.subguard.ui.ThemePalette.getCssDataUri();
                assertNotNull(cssUrl);
                assertTrue(cssUrl.endsWith(".css") || cssUrl.startsWith("data:"));
            }

            for (String darkTheme : List.of("DARK", "DARK_OBSIDIAN", "DARK_EMERALD")) {
                config.setThemeMode(darkTheme);
                assertEquals(darkTheme, config.getThemeMode());
                assertTrue(config.isDarkThemePreferred());
                com.subguard.ui.ThemePalette.setupTheme(darkTheme);
                assertTrue(com.subguard.ui.ThemePalette.isDark());
                assertEquals(darkTheme, com.subguard.ui.ThemePalette.getActivePreset().getId());
                String cssUrl = com.subguard.ui.ThemePalette.getCssDataUri();
                assertNotNull(cssUrl);
                assertTrue(cssUrl.endsWith(".css") || cssUrl.startsWith("data:"));
            }

            config.setThemeMode("SYSTEM");
            assertEquals("SYSTEM", config.getThemeMode());
            com.subguard.ui.ThemePalette.setupTheme("SYSTEM");
            assertNotNull(com.subguard.ui.ThemePalette.getCssDataUri());
        } finally {
            config.setLanguageCode(originalLang);
            config.setThemeMode(originalTheme);
        }
    }

    @Test
    void shouldAuthenticateExactAccountWhenMultipleAccountsShareSameEmailAndPassword() {
        Path dbFile = tempDir.resolve("multi_account_same_email.db");
        AccountRepository repo = new AccountRepository(dbFile);

        List<AgreementAcceptance> personalAcceptances = List.of(
                new AgreementAcceptance(null, LegalContractService.TERMS_OF_USE, LegalContractService.CURRENT_VERSION, true),
                new AgreementAcceptance(null, LegalContractService.PRIVACY_POLICY, LegalContractService.CURRENT_VERSION, true)
        );

        List<AgreementAcceptance> companyAcceptances = List.of(
                new AgreementAcceptance(null, LegalContractService.TERMS_OF_USE, LegalContractService.CURRENT_VERSION, true),
                new AgreementAcceptance(null, LegalContractService.PRIVACY_POLICY, LegalContractService.CURRENT_VERSION, true),
                new AgreementAcceptance(null, LegalContractService.COMPANY_WORKSPACE_TERMS, LegalContractService.CURRENT_VERSION, true)
        );

        UserAccount personal = repo.registerAccount(
                AccountType.PERSONAL,
                "Ahmet Kişisel",
                "same@example.com",
                "SameSecret123!",
                "Ahmet — Kişisel",
                "TRY",
                "Europe/Istanbul",
                personalAcceptances
        );

        UserAccount company = repo.registerAccount(
                AccountType.COMPANY,
                "Ahmet Şirket",
                "same@example.com",
                "SameSecret123!",
                "Ahmet A.Ş. — Şirket Alanı",
                "TRY",
                "Europe/Istanbul",
                companyAcceptances
        );

        assertNotEquals(personal.getId(), company.getId());

        // Authenticating by ID must return exactly that account, never cross-over
        Optional<UserAccount> authPersonal = repo.authenticate(personal.getId(), "SameSecret123!");
        assertTrue(authPersonal.isPresent());
        assertEquals(personal.getId(), authPersonal.get().getId());
        assertEquals(AccountType.PERSONAL, authPersonal.get().getAccountType());

        Optional<UserAccount> authCompany = repo.authenticate(company.getId(), "SameSecret123!");
        assertTrue(authCompany.isPresent());
        assertEquals(company.getId(), authCompany.get().getId());
        assertEquals(AccountType.COMPANY, authCompany.get().getAccountType());
    }
}
