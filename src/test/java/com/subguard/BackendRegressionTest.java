package com.subguard;

import com.subguard.exception.DataPersistenceException;
import com.subguard.model.*;
import com.subguard.model.Currency;
import com.subguard.pattern.singleton.AppConfigManager;
import com.subguard.pattern.strategy.FixedExchangeRateProvider;
import com.subguard.repository.InMemoryFinancialRepository;
import com.subguard.repository.SqliteFinancialRepository;
import com.subguard.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BackendRegressionTest {
    @TempDir Path dir;
    private final FixedExchangeRateProvider rates = new FixedExchangeRateProvider();

    private MonthlySubscription monthly(String title, String amount) {
        return new MonthlySubscription(title, new BigDecimal(amount), Currency.TRY,
                Category.SOFTWARE, LocalDate.of(2024, 1, 31), "test@example.com");
    }

    @Test
    void recordedPricesSurviveCatalogSynchronizationAndDatabaseReopen() {
        Path db = dir.resolve("records.db");
        var repo = new SqliteFinancialRepository(db);
        repo.setCurrentWorkspaceId("personal");
        var service = new BudgetAnalysisService(repo, rates, new BigDecimal("5000"));
        var sub = monthly("Netflix (Standart Plan)", "229.99");
        service.addRecord(sub);
        assertEquals(0, service.syncSubscriptionCatalogPrices());
        var reopened = new SqliteFinancialRepository(db);
        reopened.setCurrentWorkspaceId("personal");
        assertEquals(new BigDecimal("229.99"), reopened.findById(sub.getId()).orElseThrow().getBaseAmount());
        reopened.deleteById(sub.getId());
        var emptyReopened = new SqliteFinancialRepository(db);
        emptyReopened.setCurrentWorkspaceId("personal");
        assertEquals(0, emptyReopened.count());
    }

    @Test
    void savedWorkspaceBudgetLimitsAreIsolatedAndPreserveExplicit2500Value() {
        AppConfigManager config = AppConfigManager.getInstance();
        String wsA = "test-ws-budget-a-" + System.nanoTime();
        String wsB = "test-ws-budget-b-" + System.nanoTime();

        assertFalse(config.hasSavedMonthlyBudgetLimitForWorkspace(wsA));
        assertEquals(new BigDecimal("25000.00"),
                config.getSavedMonthlyBudgetLimitForWorkspace(wsA, new BigDecimal("25000.00")));

        config.setSavedMonthlyBudgetLimitForWorkspace(wsA, new BigDecimal("2500.00"));
        assertTrue(config.hasSavedMonthlyBudgetLimitForWorkspace(wsA));
        assertEquals(new BigDecimal("2500.00"),
                config.getSavedMonthlyBudgetLimitForWorkspace(wsA, new BigDecimal("25000.00")),
                "Açıkça kaydedilen 2500.00 TL bütçe limiti 25000.00 TL ile ezilmemelidir");

        assertFalse(config.hasSavedMonthlyBudgetLimitForWorkspace(wsB));
        assertEquals(new BigDecimal("25000.00"),
                config.getSavedMonthlyBudgetLimitForWorkspace(wsB, new BigDecimal("25000.00")),
                "Başka bir çalışma alanının bütçe kaydı yeni çalışma alanının varsayılanını değiştirmemelidir");
    }

    @Test
    void catalogMatchesPlansExactlyAndRejectsAmbiguousOrUnknownNames() {
        assertEquals(new BigDecimal("229.99"), ServiceTemplateCatalog.findMatchingPreset("Netflix (Standart Plan)").getDefaultAmount());
        assertEquals(new BigDecimal("59.99"), ServiceTemplateCatalog.findMatchingPreset("Spotify (Bireysel)").getDefaultAmount());
        assertNull(ServiceTemplateCatalog.findMatchingPreset("Netflix"));
        assertNull(ServiceTemplateCatalog.findMatchingPreset("Netflix özel anlaşmam"));
        assertNull(ServiceTemplateCatalog.findMatchingPreset("NetflixClone"));
    }

    @Test
    void annualProjectionCountsOneTimeExpensesOnceAndAvoidsAnnualRoundingDrift() {
        var service = new BudgetAnalysisService(new InMemoryFinancialRepository(), rates, new BigDecimal("5000"));
        service.addRecord(monthly("Monthly", "100"));
        service.addRecord(new AnnualSubscription("Annual", new BigDecimal("100"), Currency.TRY,
                Category.SOFTWARE, LocalDate.now(), "test@example.com", new BigDecimal("10")));
        service.addRecord(new OneTimeExpense("Current", new BigDecimal("1000"), Currency.TRY,
                Category.OTHER, LocalDate.now(), "Vendor"));
        service.addRecord(new OneTimeExpense("Old", new BigDecimal("900"), Currency.TRY,
                Category.OTHER, LocalDate.now().minusMonths(1), "Vendor"));
        var paused = monthly("Paused", "200"); paused.setActive(false); service.addRecord(paused);
        assertEquals(new BigDecimal("2290.00"), service.calculateAnnualProjectionInTRY());
        var annual = new AnnualSubscription("Odd price", new BigDecimal("100"), Currency.TRY,
                Category.SOFTWARE, LocalDate.now(), "test@example.com");
        service.addRecord(annual);
        assertEquals(new BigDecimal("2390.00"), service.calculateAnnualProjectionInTRY());
    }

    @Test
    void overloadedCalculationMethodsRespectExplicitRecordSubsets() {
        var service = new BudgetAnalysisService(new InMemoryFinancialRepository(), rates, new BigDecimal("5000"));
        var s1 = monthly("Sub 1", "100");
        var s2 = monthly("Sub 2", "300");
        s2.setCategory(Category.CLOUD);
        service.addRecord(s1);
        service.addRecord(s2);

        List<FinancialRecord> subset = List.of(s1);
        assertEquals(100.0, service.calculateMonthlyFixedBurnRateInTRY(subset), 0.001);
        assertEquals(1200.0, service.calculateAnnualizedSubscriptionCostInTRY(subset), 0.001);
        Map<Category, Double> breakdown = service.getSpendingBreakdownByCategoryInTRY(subset);
        assertEquals(1, breakdown.size());
        assertEquals(100.0, breakdown.get(Category.SOFTWARE), 0.001);
    }

    @Test
    void newWorkspaceStartsEmptyAndDemoDataLoadsOnlyWhenExplicitlyRequested() {
        Path db = dir.resolve("optional_demo.db");
        var repo = new SqliteFinancialRepository(db);
        repo.setCurrentWorkspaceId("fresh-workspace");
        var service = new BudgetAnalysisService(repo, rates, new BigDecimal("5000"));

        assertTrue(service.getAllRecords().isEmpty(), "Yeni çalışma alanı varsayılan olarak boş başlamalıdır");
        List<FinancialRecord> loaded = service.loadOptionalDemoSubscriptions(AccountType.PERSONAL, "demo@example.com");
        assertFalse(loaded.isEmpty());
        assertEquals(loaded.size(), service.getAllRecords().size());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void backupsPreserveEveryRecordFieldAndSpecialCharacters(boolean csv) {
        var monthly = new MonthlySubscription("full-id-monthly", "A, \"B\" {C} \\ D\nE", new BigDecimal("123.456"),
                Currency.EUR, Category.SOFTWARE, LocalDate.of(2020, 2, 2), LocalDate.of(2024, 1, 31), false,
                "a,\"b\"\\c\n@example.com");
        monthly.setWorkspaceId("ws-original");
        monthly.setDepartment("Tasarım, \"A\"\nİkinci satır");
        monthly.setLicenseTotalSeats(10); monthly.setLicenseUsedSeats(8);
        monthly.scheduleCancellationPlan(LocalDate.of(2026, 12, 5), 14, "İptal {neden}, \"alıntı\" \\ yol\nYeni satır");
        var annual = new AnnualSubscription("annual-id", "Annual", new BigDecimal("149.99"), Currency.USD,
                Category.CLOUD, LocalDate.of(2019, 1, 1), LocalDate.of(2020, 2, 29), true, "team@example.com", new BigDecimal("12.5"));
        annual.setWorkspaceId("ws-original"); annual.setDepartment("Engineering"); annual.setLicenseTotalSeats(30); annual.setLicenseUsedSeats(0);
        var one = new OneTimeExpense("one-id", "One time", new BigDecimal("500"), Currency.TRY,
                Category.OTHER, LocalDate.of(2022, 1, 1), LocalDate.of(2026, 1, 1), "Vendor \"A\"");
        one.setWorkspaceId("ws-original"); one.setDepartment("Finance");
        List<FinancialRecord> original = List.of(monthly, annual, one);
        var service = new ReportExportService();
        Path path = dir.resolve(csv ? "backup.csv" : "backup.json");
        if (csv) service.exportToCsv(original, rates, path); else service.exportToJson(original, rates, path);
        var restored = csv ? service.importFromCsv(path) : service.importFromJson(path);
        assertEquals(3, restored.size());
        for (int i = 0; i < original.size(); i++) {
            FinancialRecord a = original.get(i), b = restored.get(i);
            assertEquals(a.getClass(), b.getClass());
            assertEquals(a.getId(), b.getId()); assertEquals(a.getTitle(), b.getTitle());
            assertEquals(a.getBaseAmount(), b.getBaseAmount()); assertEquals(a.getCurrency(), b.getCurrency());
            assertEquals(a.getCategory(), b.getCategory()); assertEquals(a.getCreatedAt(), b.getCreatedAt());
            assertEquals(a.getWorkspaceId(), b.getWorkspaceId()); assertEquals(a.getDepartment(), b.getDepartment());
            if (a instanceof Subscription s) {
                Subscription t = (Subscription) b;
                assertEquals(s.getBillingStartDate(), t.getBillingStartDate()); assertEquals(s.isActive(), t.isActive());
                assertEquals(s.getAssociatedEmail(), t.getAssociatedEmail()); assertEquals(s.getBillingCycle(), t.getBillingCycle());
                assertEquals(s.isCancellationPlanned(), t.isCancellationPlanned());
                assertEquals(s.getPlannedCancellationDate(), t.getPlannedCancellationDate());
                assertEquals(s.getCancellationReason(), t.getCancellationReason());
                assertEquals(s.getReminderDaysBefore(), t.getReminderDaysBefore());
                assertEquals(s.getLicenseTotalSeats(), t.getLicenseTotalSeats()); assertEquals(s.getLicenseUsedSeats(), t.getLicenseUsedSeats());
            }
        }
        assertEquals(annual.getDiscountPercent(), ((AnnualSubscription) restored.get(1)).getDiscountPercent());
        assertEquals(one.getPurchaseDate(), ((OneTimeExpense) restored.get(2)).getPurchaseDate());
        assertEquals(one.getVendor(), ((OneTimeExpense) restored.get(2)).getVendor());
    }

    @Test
    void readsLegacyJsonAndCsvWithoutInventingExtendedMetadata() throws Exception {
        Path json = dir.resolve("old.json"), csv = dir.resolve("old.csv");
        Files.writeString(json, """
                [{"id":"old","title":"Spotify","type":"Aylık Abonelik","category":"STREAMING","amount":59.99,"currency":"TRY","cycle":"MONTHLY","date":"2024-01-31","emailOrVendor":"user@example.com","active":false,"discountPercent":0}]
                """);
        Files.writeString(csv, "ID,Baslik,Tur,Kategori,OrijinalTutar,ParaBirimi,AylikTLKarsiligi,PeriyotKodu,Tarih,EpostaVeyaSatici,Aktif,IndirimYuzdesi\nold,Spotify,Aylık Abonelik,STREAMING,59.99,TRY,59.99,MONTHLY,2024-01-31,user@example.com,false,0\n");
        var export = new ReportExportService();
        for (var record : List.of(export.importFromJson(json).get(0), export.importFromCsv(csv).get(0))) {
            var sub = (Subscription) record;
            assertEquals("old", sub.getId()); assertFalse(sub.isActive());
            assertEquals("Genel", sub.getDepartment()); assertEquals(1, sub.getLicenseTotalSeats());
            assertFalse(sub.isCancellationPlanned());
        }
    }

    @Test
    void rejectsCorruptBackupsInsteadOfReturningPartialData() throws Exception {
        var service = new ReportExportService();
        Path file = dir.resolve("invalid.json");
        Files.writeString(file, "[{\"title\":\"ok\",\"amount\":12}, {\"title\":\"invalid\",\"amount\":-1}]");
        assertThrows(DataPersistenceException.class, () -> service.importFromJson(file));
        Files.writeString(file, "[{\"schemaVersion\":99}]");
        assertThrows(DataPersistenceException.class, () -> service.importFromJson(file));
        Files.writeString(file, "[{\"schemaVersion\":2,\"title\":\"incomplete\",\"amount\":12}]");
        assertThrows(DataPersistenceException.class, () -> service.importFromJson(file));
        Files.writeString(file, "not json");
        assertThrows(DataPersistenceException.class, () -> service.importFromJson(file));
        Files.writeString(file, "id,\"unterminated");
        assertThrows(DataPersistenceException.class, () -> service.importFromCsv(file));
    }

    @Test
    void importingAnIdInAnotherWorkspaceCannotOverwriteTheOriginal() {
        var repo = new SqliteFinancialRepository(dir.resolve("isolation.db"));
        repo.setCurrentWorkspaceId("first");
        var original = monthly("Original", "120"); repo.save(original);
        var imported = new MonthlySubscription(original.getId(), "Replacement", new BigDecimal("1"), Currency.TRY,
                Category.SOFTWARE, LocalDate.now(), LocalDate.now(), true, "test@example.com");
        repo.setCurrentWorkspaceId("second");
        assertThrows(DataPersistenceException.class, () -> repo.save(imported));
        assertEquals(0, repo.count());
        assertThrows(DataPersistenceException.class, () -> repo.save(original));
        repo.setCurrentWorkspaceId("first");
        assertEquals("Original", repo.findById(original.getId()).orElseThrow().getTitle());
        original.setTitle("Edited by owner"); repo.save(original);
        assertEquals("Edited by owner", repo.findById(original.getId()).orElseThrow().getTitle());
    }

    @Test
    void renewalDatesPreserveTheOriginalDayAcrossShortMonthsAndLeapYears() {
        var monthly = monthly("Month end", "100");
        assertEquals(LocalDate.of(2024, 2, 29), monthly.getNextBillingDate(LocalDate.of(2024, 2, 1)));
        assertEquals(LocalDate.of(2024, 3, 31), monthly.getNextBillingDate(LocalDate.of(2024, 3, 1)));
        assertEquals(LocalDate.of(2025, 3, 31), monthly.getNextBillingDate(LocalDate.of(2025, 3, 1)));
        var annual = new AnnualSubscription("Leap", new BigDecimal("100"), Currency.TRY, Category.SOFTWARE,
                LocalDate.of(2020, 2, 29), "test@example.com");
        assertEquals(LocalDate.of(2024, 2, 29), annual.getNextBillingDate(LocalDate.of(2024, 2, 1)));
        assertEquals(LocalDate.of(2025, 2, 28), annual.getNextBillingDate(LocalDate.of(2024, 3, 1)));
    }

    @Test
    void savingNewRecordImmediatelyUpdatesFindAllAcrossRepositoryInstancesWithoutStaleCache() {
        Path db = dir.resolve("cache_test.db");
        var writerRepo = new SqliteFinancialRepository(db);
        writerRepo.setCurrentWorkspaceId("workspace-cache");
        var pollingRepo = new SqliteFinancialRepository(db);
        pollingRepo.setCurrentWorkspaceId("workspace-cache");
        var service = new BudgetAnalysisService(writerRepo, rates, new BigDecimal("5000"));

        // 1. Initial read populates cache on both instances
        assertEquals(0, service.getAllRecords().size());
        assertEquals(0, pollingRepo.findAll().size());

        // 2. Add record via writerRepo
        var sub = monthly("YouTube Premium", "79.99");
        service.addRecord(sub);

        // 3. Must be visible immediately on both writerRepo and pollingRepo (used by ReminderService)
        assertEquals(1, service.getAllRecords().size());
        assertEquals(1, pollingRepo.findAll().size());
        assertEquals("YouTube Premium", pollingRepo.findAll().get(0).getTitle());

        // 4. Update must be visible immediately across instances
        sub.setTitle("YouTube Premium Family");
        sub.scheduleCancellationPlan(LocalDate.of(2026, 11, 15), 7, "Plan değişikliği");
        service.updateRecord(sub);
        Subscription polledSub = (Subscription) pollingRepo.findAll().get(0);
        assertEquals("YouTube Premium Family", polledSub.getTitle());
        assertTrue(polledSub.isCancellationPlanned());
        assertEquals(7, polledSub.getReminderDaysBefore());
    }
}
