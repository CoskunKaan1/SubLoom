package com.subguard;

import com.subguard.model.AccountType;
import com.subguard.model.Category;
import com.subguard.model.Currency;
import com.subguard.model.MonthlySubscription;
import com.subguard.model.UserAccount;
import com.subguard.pattern.strategy.FixedExchangeRateProvider;
import com.subguard.repository.InMemoryFinancialRepository;
import com.subguard.service.AccountSecurityService;
import com.subguard.service.BudgetAnalysisService;
import com.subguard.ui.viewmodel.DashboardKpiViewModel;
import com.subguard.ui.viewmodel.SubscriptionListViewModel;
import com.subguard.ui.viewmodel.WorkspaceViewModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Faz 4.3: Grafik ekranı (Stage/Scene) açılmaksızın çalışan Headless MVVM ViewModel birim testleri.
 * {@link WorkspaceViewModel}, {@link SubscriptionListViewModel} ve {@link DashboardKpiViewModel}
 * sınıflarının JavaFX Property/FilteredList/SortedList tepkiselliğini doğrular.
 */
class HeadlessViewModelTest {

    private BudgetAnalysisService budgetService;
    private FixedExchangeRateProvider rateProvider;
    private UserAccount companyAccount;

    @BeforeEach
    void setUp() {
        InMemoryFinancialRepository repo = new InMemoryFinancialRepository();
        rateProvider = new FixedExchangeRateProvider();
        rateProvider.updateRate(Currency.USD, new BigDecimal("35.00"));
        budgetService = new BudgetAnalysisService(repo, rateProvider, new BigDecimal("10000.00"), Currency.TRY);

        String salt = AccountSecurityService.generateSalt();
        String hash = AccountSecurityService.hashPassword("Test1234!", salt);
        companyAccount = new UserAccount(
                "ws-company", AccountType.COMPANY, "Kaan Coşkun", "kaan@subloom.io",
                "SubLoom Kurumsal", hash, salt, Currency.TRY, "Europe/Istanbul", true, "2026-10-23T10:00:00"
        );
    }

    @Test
    @DisplayName("SubscriptionListViewModel arama, kategori, departman ve durum filtrelerini reaktif olarak uygulamalı")
    void shouldFilterDisplayedRecordsReactivelyInHeadlessMode() {
        MonthlySubscription s1 = new MonthlySubscription(
                "GitHub Enterprise", new BigDecimal("21.00"), Currency.USD,
                Category.SOFTWARE, LocalDate.now().plusDays(4), "devops@subloom.io"
        );
        s1.setDepartment("Mühendislik");

        MonthlySubscription s2 = new MonthlySubscription(
                "Netflix Premium", new BigDecimal("299.99"), Currency.TRY,
                Category.STREAMING, LocalDate.now().plusDays(10), "media@subloom.io"
        );
        s2.setDepartment("Pazarlama");
        s2.setActive(false);

        budgetService.addRecord(s1);
        budgetService.addRecord(s2);

        SubscriptionListViewModel listVm = new SubscriptionListViewModel(budgetService);
        assertEquals(2, listVm.displayedRecordsProperty().size());

        // Arama sorgusu filtresi
        listVm.searchQueryProperty().set("GitHub");
        assertEquals(1, listVm.displayedRecordsProperty().size());
        assertEquals("GitHub Enterprise", listVm.displayedRecordsProperty().get(0).getTitle());

        // Arama temizle, kategori filtresi uygula
        listVm.searchQueryProperty().set("");
        listVm.selectedCategoryFilterProperty().set(Category.STREAMING);
        assertEquals(1, listVm.displayedRecordsProperty().size());
        assertEquals("Netflix Premium", listVm.displayedRecordsProperty().get(0).getTitle());

        // Kategori temizle, departman filtresi uygula
        listVm.selectedCategoryFilterProperty().set(null);
        listVm.selectedDepartmentFilterProperty().set("Mühendislik");
        assertEquals(1, listVm.displayedRecordsProperty().size());
        assertEquals("GitHub Enterprise", listVm.displayedRecordsProperty().get(0).getTitle());

        // Departman temizle, durum filtresi uygula
        listVm.selectedDepartmentFilterProperty().set(null);
        listVm.selectedStatusFilterProperty().set("Pasif");
        assertEquals(1, listVm.displayedRecordsProperty().size());
        assertEquals("Netflix Premium", listVm.displayedRecordsProperty().get(0).getTitle());
    }

    @Test
    @DisplayName("WorkspaceViewModel ve DashboardKpiViewModel KPI ve kur özelliklerini doğru güncellemeli")
    void shouldUpdateWorkspaceAndDashboardKpiPropertiesInHeadlessMode() {
        MonthlySubscription sub = new MonthlySubscription(
                "AWS Production", new BigDecimal("100.00"), Currency.USD,
                Category.CLOUD, LocalDate.now().plusDays(3), "cloud@subloom.io"
        ); // 3500 TRY / ay
        budgetService.addRecord(sub);

        WorkspaceViewModel wsVm = new WorkspaceViewModel(companyAccount, budgetService, rateProvider, true);
        DashboardKpiViewModel kpiVm = new DashboardKpiViewModel(budgetService, AccountType.COMPANY);

        assertEquals(companyAccount, wsVm.currentAccountProperty().get());
        assertEquals(Currency.TRY, wsVm.baseCurrencyProperty().get());
        assertTrue(wsVm.companyModeProperty().get());
        assertTrue(wsVm.usdRateFormattedProperty().get().contains("35"));
        assertTrue(wsVm.upcomingAlertBadgeTextProperty().get().contains("1"));

        assertTrue(kpiVm.monthlyTotalFormattedProperty().get().contains("3"));
        assertTrue(kpiVm.annualForecastFormattedProperty().get().contains("42"));
        assertEquals("AWS Production", kpiVm.nextPaymentDueFormattedProperty().get());
        assertEquals(1, kpiVm.categoryDistributionProperty().size());
        assertEquals(0.35, kpiVm.companyBudgetProgressProperty().get(), 0.01);
    }
}
